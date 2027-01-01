package com.nyyrox.aniverse.player

import androidx.compose.foundation.progressSemantics
import androidx.compose.ui.zIndex
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.view.TextureView
import android.os.Build
import androidx.compose.material.icons.filled.Add

import android.view.LayoutInflater
import android.os.Message
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebResourceError
import androidx.annotation.OptIn
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import com.nyyrox.aniverse.data.SkipInterval
import com.nyyrox.aniverse.data.SubtitleCue
import com.nyyrox.aniverse.data.aniskip.AniSkipRepository
import com.nyyrox.aniverse.data.skip.TmdbSkipRepository
import com.nyyrox.aniverse.data.subtitles.SubtitleParser
import com.nyyrox.aniverse.data.subtitles.TranslationService
import com.nyyrox.aniverse.data.subtitles.findCueAt
import com.nyyrox.aniverse.data.subtitles.findCueIndexAt
import com.nyyrox.aniverse.data.subtitles.findActiveCuesAt
import kotlinx.coroutines.Dispatchers
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.UploadFile
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.MainActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import com.nyyrox.aniverse.data.extractor.StreamServerOption
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Downloading
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.subtitles.SubtitleRepository
import com.nyyrox.aniverse.data.subtitles.SubtitleTrack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.material.icons.filled.Groups
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.CompositionLocalProvider
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.nyyrox.aniverse.service.PlayerNotificationService
import com.nyyrox.aniverse.ui.theme.OttPillShape
import com.nyyrox.aniverse.ui.theme.OttPrimary
import com.nyyrox.aniverse.ui.theme.OttSecondary
import com.nyyrox.aniverse.ui.theme.OttSurfaceElevated
import com.nyyrox.aniverse.ui.theme.OttTextMuted
import com.nyyrox.aniverse.ui.theme.OttTextSecondary
import com.nyyrox.aniverse.util.UserPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

enum class PlayerEngineMode {
    SNIFFING,
    NATIVE_EXO,
    IFRAME_FALLBACK
}

private fun formatAudioTrackLabel(format: androidx.media3.common.Format, index: Int): String {
    val rawLabel = format.label?.trim()
    val rawLang = (format.language ?: "").trim().lowercase(Locale.US)
    val rawId = (format.id ?: "").trim().lowercase(Locale.US)

    val isGenericLabel = rawLabel.isNullOrBlank() ||
            rawLabel.equals("audio", ignoreCase = true) ||
            rawLabel.equals("main", ignoreCase = true) ||
            rawLabel.equals("default", ignoreCase = true) ||
            rawLabel.matches(Regex("^(audio|track|stream|sound)[_ -]*\\d*$", RegexOption.IGNORE_CASE))

    val langCode = when {
        rawLang.isNotBlank() && rawLang != "und" -> rawLang
        rawId.contains("jpn") || rawId.contains("ja") || (!rawLabel.isNullOrBlank() && (rawLabel.contains("jap", ignoreCase = true) || rawLabel.contains("native", ignoreCase = true))) -> "ja"
        rawId.contains("eng") || rawId.contains("en") || (!rawLabel.isNullOrBlank() && (rawLabel.contains("eng", ignoreCase = true) || rawLabel.contains("dub", ignoreCase = true))) -> "en"
        rawId.contains("hin") || rawId.contains("hi") || (!rawLabel.isNullOrBlank() && rawLabel.contains("hin", ignoreCase = true)) -> "hi"
        rawId.contains("tam") || rawId.contains("ta") || (!rawLabel.isNullOrBlank() && rawLabel.contains("tam", ignoreCase = true)) -> "ta"
        rawId.contains("tel") || rawId.contains("te") || (!rawLabel.isNullOrBlank() && rawLabel.contains("tel", ignoreCase = true)) -> "te"
        rawId.contains("ben") || rawId.contains("bn") || (!rawLabel.isNullOrBlank() && rawLabel.contains("ben", ignoreCase = true)) -> "bn"
        rawId.contains("mal") || rawId.contains("ml") || (!rawLabel.isNullOrBlank() && rawLabel.contains("mal", ignoreCase = true)) -> "ml"
        rawId.contains("kan") || rawId.contains("kn") || (!rawLabel.isNullOrBlank() && rawLabel.contains("kan", ignoreCase = true)) -> "kn"
        rawId.contains("mar") || rawId.contains("mr") || (!rawLabel.isNullOrBlank() && rawLabel.contains("mar", ignoreCase = true)) -> "mr"
        rawId.contains("kor") || rawId.contains("ko") || (!rawLabel.isNullOrBlank() && rawLabel.contains("kor", ignoreCase = true)) -> "ko"
        rawId.contains("zho") || rawId.contains("chi") || rawId.contains("zh") || (!rawLabel.isNullOrBlank() && rawLabel.contains("chi", ignoreCase = true)) -> "zh"
        rawId.contains("spa") || rawId.contains("es") || (!rawLabel.isNullOrBlank() && rawLabel.contains("spa", ignoreCase = true)) -> "es"
        rawId.contains("fre") || rawId.contains("fra") || rawId.contains("fr") || (!rawLabel.isNullOrBlank() && rawLabel.contains("fre", ignoreCase = true)) -> "fr"
        rawId.contains("ger") || rawId.contains("deu") || rawId.contains("de") || (!rawLabel.isNullOrBlank() && rawLabel.contains("ger", ignoreCase = true)) -> "de"
        rawId.contains("ita") || rawId.contains("it") || (!rawLabel.isNullOrBlank() && rawLabel.contains("ita", ignoreCase = true)) -> "it"
        rawId.contains("por") || rawId.contains("pt") || (!rawLabel.isNullOrBlank() && rawLabel.contains("por", ignoreCase = true)) -> "pt"
        rawId.contains("rus") || rawId.contains("ru") || (!rawLabel.isNullOrBlank() && rawLabel.contains("rus", ignoreCase = true)) -> "ru"
        rawId.contains("ara") || rawId.contains("ar") || (!rawLabel.isNullOrBlank() && rawLabel.contains("ara", ignoreCase = true)) -> "ar"
        rawId.contains("ind") || rawId.contains("id") || (!rawLabel.isNullOrBlank() && rawLabel.contains("ind", ignoreCase = true)) -> "id"
        rawId.contains("tha") || rawId.contains("th") || (!rawLabel.isNullOrBlank() && rawLabel.contains("tha", ignoreCase = true)) -> "th"
        rawId.contains("vie") || rawId.contains("vi") || (!rawLabel.isNullOrBlank() && rawLabel.contains("vie", ignoreCase = true)) -> "vi"
        else -> ""
    }

    val languageName = when (langCode) {
        "ja", "jpn" -> "Japanese (Original)"
        "en", "eng" -> "English (Dub)"
        "hi", "hin" -> "Hindi (Dub)"
        "ta", "tam" -> "Tamil (Dub)"
        "te", "tel" -> "Telugu (Dub)"
        "bn", "ben" -> "Bengali (Dub)"
        "ml", "mal" -> "Malayalam (Dub)"
        "kn", "kan" -> "Kannada (Dub)"
        "mr", "mar" -> "Marathi (Dub)"
        "ko", "kor" -> "Korean"
        "zh", "zho", "chi" -> "Chinese"
        "es", "spa" -> "Spanish"
        "fr", "fra", "fre" -> "French"
        "de", "deu", "ger" -> "German"
        "it", "ita" -> "Italian"
        "pt", "por" -> "Portuguese"
        "ru", "rus" -> "Russian"
        "ar", "ara" -> "Arabic"
        "id", "ind" -> "Indonesian"
        "th", "tha" -> "Thai"
        "vi", "vie" -> "Vietnamese"
        else -> try {
            if (langCode.isNotBlank()) Locale(langCode).getDisplayLanguage(Locale.ENGLISH).replaceFirstChar { it.uppercase() } else ""
        } catch (_: Exception) { "" }
    }

    val baseTitle = when {
        !rawLabel.isNullOrBlank() && rawLabel.contains("native", ignoreCase = true) -> "Japanese (Native)"
        !rawLabel.isNullOrBlank() && (rawLabel.contains("english-2", ignoreCase = true) || rawLabel.equals("english", ignoreCase = true)) -> "English (Dub)"
        !isGenericLabel -> rawLabel!!
        languageName.isNotBlank() -> languageName
        else -> "Audio Track ${index + 1}"
    }

    val channelInfo = when (format.channelCount) {
        1 -> " (Mono)"
        2 -> " (Stereo)"
        6 -> " (5.1)"
        8 -> " (7.1)"
        else -> ""
    }

    val codecTag = when (format.sampleMimeType?.lowercase(Locale.US)) {
        MimeTypes.AUDIO_AC3 -> "AC3"
        MimeTypes.AUDIO_E_AC3 -> "EAC3"
        MimeTypes.AUDIO_E_AC3_JOC -> "Dolby Digital+"
        MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_EXPRESS -> "DTS"
        MimeTypes.AUDIO_DTS_HD -> "DTS-HD"
        MimeTypes.AUDIO_TRUEHD -> "TrueHD"
        MimeTypes.AUDIO_OPUS -> "Opus"
        MimeTypes.AUDIO_FLAC -> "FLAC"
        MimeTypes.AUDIO_VORBIS -> "Vorbis"
        MimeTypes.AUDIO_ALAC -> "ALAC"
        else -> ""
    }
    val codecSuffix = if (codecTag.isNotBlank()) " · $codecTag" else ""

    return if (!isGenericLabel && languageName.isNotBlank() && !rawLabel!!.contains(languageName, ignoreCase = true)) {
        "$rawLabel ($languageName)$channelInfo$codecSuffix"
    } else {
        "$baseTitle$channelInfo$codecSuffix"
    }
}

data class AudioTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val isSelected: Boolean,
    val channelCount: Int = 2,
    val sampleMimeType: String? = null,
    val isSupported: Boolean = true
)

internal fun scoreAudioTrackFormatRank(
    sampleMimeType: String?,
    channelCount: Int,
    isSupported: Boolean
): Int {
    if (!isSupported) return -1000
    val chScore = when {
        channelCount >= 8 -> 400
        channelCount >= 6 -> 300
        channelCount >= 3 -> 150
        channelCount == 2 -> 50
        else -> 10
    }
    val mimeScore = when (sampleMimeType?.lowercase(Locale.US)) {
        MimeTypes.AUDIO_E_AC3_JOC -> 95
        MimeTypes.AUDIO_E_AC3 -> 85
        MimeTypes.AUDIO_TRUEHD -> 80
        MimeTypes.AUDIO_DTS_HD -> 75
        MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_EXPRESS -> 65
        MimeTypes.AUDIO_AC3 -> 55
        MimeTypes.AUDIO_OPUS, MimeTypes.AUDIO_FLAC -> 45
        MimeTypes.AUDIO_AAC -> 25
        else -> 10
    }
    return chScore + mimeScore
}

internal fun detectHdrLabelFromFormat(videoFormat: Format?, specHint: String): String {
    val mime = videoFormat?.sampleMimeType?.lowercase(Locale.US).orEmpty()
    val codecs = videoFormat?.codecs?.lowercase(Locale.US).orEmpty()
    val transfer = videoFormat?.colorInfo?.colorTransfer ?: Format.NO_VALUE
    val bitDepth = videoFormat?.colorInfo?.lumaBitdepth ?: Format.NO_VALUE
    val hintLower = specHint.lowercase(Locale.US)
    return when {
        mime == MimeTypes.VIDEO_DOLBY_VISION || codecs.startsWith("dvhe") || codecs.startsWith("dvh1") || codecs.startsWith("dav1") -> "Dolby Vision"
        transfer == C.COLOR_TRANSFER_ST2084 -> when {
            hintLower.contains("hdr10+") -> "HDR10+"
            else -> "HDR10"
        }
        transfer == C.COLOR_TRANSFER_HLG -> "HLG HDR"
        hintLower.contains("dolby vision") || Regex("""\bdv\b""").containsMatchIn(hintLower) -> "Dolby Vision"
        hintLower.contains("hdr10+") -> "HDR10+"
        hintLower.contains("hdr10") -> "HDR10"
        hintLower.contains("hdr") -> "HDR"
        bitDepth >= 10 -> "10-bit SDR"
        else -> "SDR"
    }
}

data class StreamPlaybackInfo(
    val server: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val fps: Float = 0f,
    val videoCodec: String = "",
    val colorFormat: String = "SDR",
    val bitDepth: Int = 8,
    val videoBitrateBps: Long = 0L,
    val audioCodec: String = "",
    val audioChannels: Int = 0,
    val audioSampleRateHz: Int = 0,
    val audioBitrateBps: Long = 0L,
    val container: String = "",
    val surfaceMode: String = ""
)

data class QualityTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val height: Int,
    val bitrate: Int,
    val label: String,
    val isSelected: Boolean
)

data class SubtitleTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val isSelected: Boolean
)

data class CinePlayerAudioOption(
    val id: String,
    val label: String,
    val isSelected: Boolean = false
)

data class CinePlayerQualityOption(
    val id: String,
    val label: String,
    val isSelected: Boolean = false,
    val streamUrl: String? = null,
    val resolutionNum: Int? = null,
    val sizeLabel: String? = null,
    val sizeBytes: Long? = null,
    val format: String = "mp4",
    val isDownloadOnly: Boolean = false
)

data class CaptionCustomization(
    val fontSizeSp: Float = 18f,
    val sizeScale: Float = 1.0f,
    val sizePreset: String = "Medium",
    val fontFamilyName: String = "Roboto",
    val textColor: Color = Color.White,
    val bgAlpha: Float = 0.55f,
    val bgColor: Color = Color.Black,
    val hasBgBox: Boolean = true,
    val boxCornerRadiusDp: Float = 6f,
    val textAlpha: Float = 1.0f,
    val hasShadow: Boolean = true,
    val isBold: Boolean = true,
    val isItalic: Boolean = false,
    val isUppercase: Boolean = false,
    val letterSpacingSp: Float = 0f,
    val weightPreset: String = "Normal",
    val hasStroke: Boolean = true,
    val strokeColor: Color = Color.Black,
    val strokeWidth: Float = 3.0f,
    val activePreset: String = "Default",
    val bottomPaddingDp: Float = 18f
)

enum class CaptionPlayStatus {
    OFF,
    DOWNLOADING,
    PLAYING,
    ERROR
}

@Composable
private fun CinePillIndicator(
    fraction: Float,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    val f = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xE6141416))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
        Box(
            modifier = Modifier
                .width(92.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.20f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(f)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
        Text(
            text = "${(f * 100).toInt()}%",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.width(34.dp)
        )
    }
}

@Composable
private fun DoubleTapSeekOverlay(
    isForward: Boolean,
    accumulatedSeconds: Int,
    triggerKey: Int,
    transitionStyle: SeekTransitionStyle = SeekTransitionStyle.CHEVRON_SWEEP,
    modifier: Modifier = Modifier
) {
    val alphaAnim = remember { Animatable(0f) }
    val offsetAnim = remember { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        alphaAnim.snapTo(0.9f)
        offsetAnim.snapTo(if (isForward) -4f else 4f)
        offsetAnim.animateTo(
            targetValue = if (isForward) 4f else -4f,
            animationSpec = tween(200, easing = FastOutSlowInEasing)
        )
        alphaAnim.animateTo(0.6f, tween(140))
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .fillMaxWidth(0.40f)
            .clip(
                if (isForward) RoundedCornerShape(topStart = 100.dp, bottomStart = 100.dp)
                else RoundedCornerShape(topEnd = 100.dp, bottomEnd = 100.dp)
            )
            .background(
                Brush.horizontalGradient(
                    if (isForward) listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.04f),
                        Color.White.copy(alpha = 0.12f)
                    ) else listOf(
                        Color.White.copy(alpha = 0.12f),
                        Color.White.copy(alpha = 0.04f),
                        Color.Transparent
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.offset(x = offsetAnim.value.dp).graphicsLayer { this.alpha = alphaAnim.value }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((-4).dp)
            ) {
                Icon(
                    imageVector = if (isForward) Icons.Default.ChevronRight else Icons.Default.ChevronLeft,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                Icon(
                    imageVector = if (isForward) Icons.Default.ChevronRight else Icons.Default.ChevronLeft,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "${if (isForward) "+" else "-"}${accumulatedSeconds}s",
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            )
        }
    }
}

private enum class PlayerSettingsTab {
    MAIN,
    QUALITY,
    SERVER,
    STREAM_INFO,
    ORIENTATION,
    SPEED,
    AUDIO,
    THEME_PACKS,
    GESTURES,
    PICTURE,
    SLEEP_TIMER,
    SEARCH_MATCH,
    DECODER
}

internal fun applyPlayerFullscreenWindowBars(activity: ComponentActivity, fullscreen: Boolean) {
    val window = activity.window ?: return
    androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val attrs = window.attributes
        val desiredCutout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (attrs.layoutInDisplayCutoutMode != desiredCutout) {
            attrs.layoutInDisplayCutoutMode = desiredCutout
            window.attributes = attrs
        }
    }
    val insetsController = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
    if (fullscreen) {
        insetsController.systemBarsBehavior =
            androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        window.decorView.postDelayed({
            if (!activity.isDestroyed && !activity.isFinishing) {
                val ctrl = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                ctrl.systemBarsBehavior =
                    androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                ctrl.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }, 280L)
    } else {
        insetsController.systemBarsBehavior =
            androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        insetsController.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        androidx.core.view.ViewCompat.requestApplyInsets(window.decorView)
        window.decorView.post {
            if (!activity.isDestroyed && !activity.isFinishing) {
                val ctrl = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                ctrl.systemBarsBehavior =
                    androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                ctrl.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                androidx.core.view.ViewCompat.requestApplyInsets(window.decorView)
            }
        }
    }
}

@Composable
internal fun PlayerFullscreenWindowEffect(
    isFullscreen: Boolean,
    defaultOrientation: Int
) {
    val context = LocalContext.current
    val activity = remember(context) { context as? ComponentActivity }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    DisposableEffect(activity, isFullscreen, defaultOrientation, lifecycleOwner) {
        val act = activity
        if (act != null) {
            act.requestedOrientation = if (isFullscreen) {
                android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                defaultOrientation
            }
            applyPlayerFullscreenWindowBars(act, isFullscreen)
        }
        val focusListener = if (act != null && isFullscreen) {
            android.view.ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
                if (hasFocus) {
                    act.window.decorView.post { applyPlayerFullscreenWindowBars(act, true) }
                }
            }
        } else null
        if (act != null && focusListener != null) {
            act.window.decorView.viewTreeObserver.addOnWindowFocusChangeListener(focusListener)
        }
        val lifecycleObserver = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (act != null && event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                applyPlayerFullscreenWindowBars(act, isFullscreen)
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            if (act != null && focusListener != null) {
                runCatching {
                    act.window.decorView.viewTreeObserver.removeOnWindowFocusChangeListener(focusListener)
                }
            }
        }
    }

    // Fallback timer: if OEM/system fails to hide status bar or nav gesture bar in fullscreen, re-apply automatically
    LaunchedEffect(activity, isFullscreen) {
        val act = activity ?: return@LaunchedEffect
        if (!isFullscreen) return@LaunchedEffect
        delay(600L)
        if (!act.isDestroyed && !act.isFinishing) {
            applyPlayerFullscreenWindowBars(act, true)
        }
        while (true) {
            delay(2000L)
            if (act.isDestroyed || act.isFinishing) break
            val rootInsets = androidx.core.view.ViewCompat.getRootWindowInsets(act.window.decorView)
            val barsStillVisible = rootInsets == null ||
                rootInsets.isVisible(androidx.core.view.WindowInsetsCompat.Type.statusBars()) ||
                rootInsets.isVisible(androidx.core.view.WindowInsetsCompat.Type.navigationBars())
            if (barsStillVisible) {
                applyPlayerFullscreenWindowBars(act, true)
            }
        }
    }

    DisposableEffect(activity, defaultOrientation) {
        onDispose {
            val act = activity ?: return@onDispose
            act.requestedOrientation = defaultOrientation
            applyPlayerFullscreenWindowBars(act, false)
            act.window?.decorView?.postDelayed({
                if (!act.isDestroyed && !act.isFinishing && act.requestedOrientation == defaultOrientation) {
                    applyPlayerFullscreenWindowBars(act, false)
                }
            }, 180L)
        }
    }
}

data class CinePlayerProps(
    val title: String,
    val episode: Int,
    val episodeTitle: String? = null,
    val nextEpisodeTitle: String? = null,
    val nextEpisodeImage: String? = null,
    val posterUrl: String? = null,
    val logoUrl: String? = null,
    val overview: String? = null,
    val metaYear: String? = null,
    val metaRating: String? = null,
    val metaGenres: List<String> = emptyList(),
    val metaCast: List<String> = emptyList(),
    val streamUrl: String,
    val isDirectStream: Boolean,
    val isHls: Boolean = false,
    val isSeekable: Boolean = true,
    val isDub: Boolean = false,
    val audioMode: String? = null,
    val isFullscreen: Boolean = false,
    val onToggleFullscreen: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onCollapseToMiniPlayer: (() -> Unit)? = null,
    val onDragDownDelta: ((Float) -> Unit)? = null,
    val onDragDownRelease: ((Float) -> Unit)? = null,
    val modifier: Modifier = Modifier,
    val initialTimeMs: Long = 0L,
    val startPaused: Boolean = false,
    val externalSubtitles: List<SubtitleTrack> = emptyList(),
    val headers: Map<String, String> = emptyMap(),
    val malId: Int? = null,
    val anilistId: Int = 0,
    val season: Int = 1,
    val maxEpisode: Int = 1,
    val episodeItems: List<CinePlayerEpisodeItem> = emptyList(),
    val onSelectEpisode: ((Int) -> Unit)? = null,
    val hasPreviousEpisode: Boolean = false,
    val onPreviousEpisode: () -> Unit = {},
    val hasNextEpisode: Boolean = false,
    val onNextEpisode: () -> Unit = {},
    val isAutoPlayNext: Boolean = true,
    val onToggleAutoPlayNext: (Boolean) -> Unit = {},
    val isAutoSkipIntroOutro: Boolean = false,
    val onToggleAutoSkipIntroOutro: (Boolean) -> Unit = {},
    val isAutoServer: Boolean = true,
    val onToggleAutoServer: ((Boolean) -> Unit)? = null,
    val onProgressUpdate: (currentMs: Long, durationMs: Long) -> Unit = { _, _ -> },
    val onPlaybackFailed: () -> Unit = {},
    val onRefreshLiveStream: (() -> Unit)? = null,
    val availableServers: List<StreamServerOption> = emptyList(),
    val onSelectServer: ((StreamServerOption) -> Unit)? = null,
    val onSearchMatchClick: (() -> Unit)? = null,
    val onSearchSource: (suspend (String) -> List<com.nyyrox.aniverse.data.movie.MovieManualCandidate>)? = null,
    val onPickSearchMatch: ((com.nyyrox.aniverse.data.movie.MovieManualCandidate) -> Unit)? = null,
    val serverName: String = "",
    val hasDubAvailable: Boolean = true,
    val onSwitchAudioStream: ((Boolean) -> Unit)? = null,
    val externalAudioTracks: List<CinePlayerAudioOption> = emptyList(),
    val onSelectAudioTrack: ((CinePlayerAudioOption) -> Unit)? = null,
    val onActiveAudioTracksState: ((selectedTrack: AudioTrackInfo?, isMultiAudio: Boolean) -> Unit)? = null,
    val externalQualityTracks: List<CinePlayerQualityOption> = emptyList(),
    val isAutoQuality: Boolean = true,
    val onSelectAutoQuality: (() -> Unit)? = null,
    val onSelectQualityTrack: ((CinePlayerQualityOption) -> Unit)? = null,
    val onAutoSwitchQualityTrack: ((CinePlayerQualityOption) -> Unit)? = null,
    val externalAudioUrl: String? = null,
    val externalAudioUserAgent: String? = null,
    val externalAudioTrackOnly: Boolean = false,
    val isChunkedAdaptiveVideo: Boolean = false,
    val serverSkipIntervals: List<SkipInterval> = emptyList(),
    val onDownload: (() -> Unit)? = null,
    val isDownloaded: Boolean = false,
    val isDownloading: Boolean = false,
    val isPartyGuest: Boolean = false,
    val watchPartyActive: Boolean = false,
    val watchPartyPeersCount: Int = 0,
    val onWatchTogetherClick: (() -> Unit)? = null,
    val watchPartyController: com.nyyrox.aniverse.party.WatchPartyController? = null,
    val onExoPlayerAvailable: ((androidx.media3.exoplayer.ExoPlayer) -> Unit)? = null,
    val isTrailerMode: Boolean = false,
    val isMovie: Boolean = false,
    val isSeries: Boolean = false,
    val isLiveStream: Boolean = false,
    val useStreamProxy: Boolean = false,
    val isDash: Boolean = false,
    val drmScheme: String? = null,
    val drmKeyId: String? = null,
    val drmKey: String? = null,
    val drmLicenseUrl: String? = null,
    val drmHeaders: Map<String, String> = emptyMap(),
    val tmdbId: Int = 0,
    val imdbId: String? = null,
    val preferBestQuality: Boolean = true,
    val onTogglePreferBestQuality: ((Boolean) -> Unit)? = null,
    val streamSpecLabel: String = ""
)

@OptIn(UnstableApi::class)
@Composable
fun CinePlayerView(
    props: CinePlayerProps,
    modifier: Modifier = Modifier
) {
    val title = props.title
    val episode = props.episode
    val episodeTitle = props.episodeTitle
    val nextEpisodeTitle = props.nextEpisodeTitle
    val nextEpisodeImage = props.nextEpisodeImage
    val streamUrl = props.streamUrl
    val isDirectStream = props.isDirectStream
    val isDub = props.isDub
    val isFullscreen = props.isFullscreen
    val onToggleFullscreen = props.onToggleFullscreen
    val onBack = props.onBack
    val onCollapseToMiniPlayer = props.onCollapseToMiniPlayer
    val onDragDownDelta = props.onDragDownDelta
    val onDragDownRelease = props.onDragDownRelease
    val initialTimeMs = props.initialTimeMs
    val startPaused = props.startPaused
    val externalSubtitles = props.externalSubtitles
    val headers = props.headers
    val malId = props.malId
    val anilistId = props.anilistId
    val season = props.season
    val maxEpisode = props.maxEpisode
    val onSelectEpisode = props.onSelectEpisode
    val hasPreviousEpisode = props.hasPreviousEpisode
    val onPreviousEpisode = props.onPreviousEpisode
    val hasNextEpisode = props.hasNextEpisode
    val onNextEpisode = props.onNextEpisode
    val isAutoPlayNext = props.isAutoPlayNext
    val onToggleAutoPlayNext = props.onToggleAutoPlayNext
    val isAutoSkipIntroOutro = props.isAutoSkipIntroOutro
    val onToggleAutoSkipIntroOutro = props.onToggleAutoSkipIntroOutro
    val onProgressUpdate = props.onProgressUpdate
    val onPlaybackFailed = props.onPlaybackFailed
    val availableServers = props.availableServers
    val onSelectServer = props.onSelectServer
    val serverName = props.serverName
    val hasDubAvailable = props.hasDubAvailable
    val onSwitchAudioStream = props.onSwitchAudioStream
    val externalAudioTracks = props.externalAudioTracks
    val onSelectAudioTrack = props.onSelectAudioTrack
    val onActiveAudioTracksState = props.onActiveAudioTracksState
    val externalQualityTracks = props.externalQualityTracks
    val isAutoQuality = props.isAutoQuality
    val onSelectAutoQuality = props.onSelectAutoQuality
    val onSelectQualityTrack = props.onSelectQualityTrack
    val onAutoSwitchQualityTrack = props.onAutoSwitchQualityTrack
    val externalAudioUrl = props.externalAudioUrl
    val externalAudioUserAgent = props.externalAudioUserAgent
    val externalAudioTrackOnly = props.externalAudioTrackOnly
    val isChunkedAdaptiveVideo = props.isChunkedAdaptiveVideo
    val serverSkipIntervals = props.serverSkipIntervals
    val isPartyGuest = props.isPartyGuest || (props.watchPartyController?.isPartyGuest == true)
    val watchPartyActive = props.watchPartyActive || (props.watchPartyController != null)
    val watchPartyPeersCount = props.watchPartyController?.room?.peers?.collectAsState()?.value?.size ?: props.watchPartyPeersCount
    val onWatchTogetherClick = props.onWatchTogetherClick
    val isTrailerMode = props.isTrailerMode
    val isMovie = props.isMovie
    val isSeries = props.isSeries
    val tmdbId = props.tmdbId
    val imdbId = props.imdbId
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val liveChatConfig = androidx.compose.ui.platform.LocalConfiguration.current
    val isLiveChatAllowed = props.watchPartyController != null &&
        isFullscreen &&
        (liveChatConfig.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE ||
            liveChatConfig.screenWidthDp > liveChatConfig.screenHeightDp)
    var isLiveChatOpen by remember(props.watchPartyController) { mutableStateOf(false) }
    LaunchedEffect(isLiveChatAllowed) {
        if (!isLiveChatAllowed && isLiveChatOpen) {
            isLiveChatOpen = false
        }
    }
    val partyChatList = props.watchPartyController?.chat?.collectAsState()?.value.orEmpty()
    val partyMicActive = props.watchPartyController?.room?.micActive?.collectAsState()?.value ?: false
    var lastSeenChatCount by remember(props.watchPartyController) { mutableIntStateOf(0) }
    LaunchedEffect(isLiveChatOpen, partyChatList.size) {
        if (isLiveChatOpen) {
            lastSeenChatCount = partyChatList.size
        }
    }
    val unreadLiveChatCount = if (isLiveChatOpen) 0 else (partyChatList.size - lastSeenChatCount).coerceAtLeast(0)

    val liveMicPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            props.watchPartyController?.setMicEnabled(true)
        } else {
            android.widget.Toast.makeText(context, "Microphone permission is required for voice chat", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val storageManager = remember { com.nyyrox.aniverse.data.StorageManager(context) }
    var playerCustomization by remember { mutableStateOf(storageManager.getCinePlayerCustomization()) }
    val currentGestureSettings by rememberUpdatedState(playerCustomization.gestures)
    val currentIsFullscreen by rememberUpdatedState(isFullscreen)
    val currentOnCollapseToMiniPlayer by rememberUpdatedState(onCollapseToMiniPlayer)
    val currentOnDragDownDelta by rememberUpdatedState(onDragDownDelta)
    val currentOnDragDownRelease by rememberUpdatedState(onDragDownRelease)
    val currentIsPartyGuest by rememberUpdatedState(isPartyGuest)
    val themePalette = remember(playerCustomization.themeId) { PlayerThemePalette.fromId(playerCustomization.themeId) }

    // Lock position normalized fractions
    var lockXFraction by remember(playerCustomization.placement) {
        mutableFloatStateOf(
            when (playerCustomization.placement.lockAnchor) {
                LockScreenAnchor.TOP_LEFT -> 0.03f
                LockScreenAnchor.TOP_RIGHT -> 0.92f
                LockScreenAnchor.BOTTOM_LEFT -> 0.03f
                LockScreenAnchor.BOTTOM_RIGHT -> 0.92f
                LockScreenAnchor.TOP_CENTER -> 0.48f
                LockScreenAnchor.CUSTOM_FREEHAND -> playerCustomization.placement.lockCustomXFraction
            }
        )
    }
    var lockYFraction by remember(playerCustomization.placement) {
        mutableFloatStateOf(
            when (playerCustomization.placement.lockAnchor) {
                LockScreenAnchor.TOP_LEFT -> 0.05f
                LockScreenAnchor.TOP_RIGHT -> 0.05f
                LockScreenAnchor.BOTTOM_LEFT -> 0.88f
                LockScreenAnchor.BOTTOM_RIGHT -> 0.88f
                LockScreenAnchor.TOP_CENTER -> 0.05f
                LockScreenAnchor.CUSTOM_FREEHAND -> playerCustomization.placement.lockCustomYFraction
            }
        )
    }

    val initialAutoPlay = remember(isAutoPlayNext) {
        if (isAutoPlayNext) true else storageManager.isAutoPlayNext()
    }
    var autoPlayNextEnabled by remember(initialAutoPlay) { mutableStateOf(initialAutoPlay) }
    // the player listener lives in a long-running effect; plain params would be stale there
    val hasNextNow by rememberUpdatedState(hasNextEpisode)
    val onNextNow by rememberUpdatedState(onNextEpisode)
    val autoPlayNow by rememberUpdatedState(autoPlayNextEnabled)
    var sleepTimerMinutes by remember { mutableIntStateOf(0) } // 0 = off, -1 = end of episode, >0 = minutes
    var sleepTimerRemainingSec by remember { mutableIntStateOf(0) }
    val sleepTimerNow by rememberUpdatedState(sleepTimerMinutes)
    val initialAutoSkip = remember(isAutoSkipIntroOutro) {
        if (isAutoSkipIntroOutro) true else storageManager.isAutoSkipIntroOutro()
    }
    var autoSkipIntroOutroEnabled by remember(initialAutoSkip) { mutableStateOf(initialAutoSkip) }
    var nextEpisodePreviewEnabled by remember { mutableStateOf(storageManager.isNextEpisodePreviewEnabled()) }
    var isAutoServer by remember(props.isAutoServer) { mutableStateOf(storageManager.isAutoServerEnabled()) }
    var isNextTriggered by remember(episode, streamUrl) { mutableStateOf(false) }
    var isUpNextCanceled by remember(episode, streamUrl) { mutableStateOf(false) }
    var showPlayerSettingsModal by remember { mutableStateOf(false) }
    var activeSettingsTab by remember { mutableStateOf(PlayerSettingsTab.MAIN) }
    var showEpisodesOverlay by remember { mutableStateOf(false) }
    var showCcAudioSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    val deviceProfile = LocalZenkaiDeviceProfile.current
    var videoFilters by remember { mutableStateOf(storageManager.getVideoFilters()) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    val upscalePrefs = remember { context.getSharedPreferences("cine_upscaler", Context.MODE_PRIVATE) }
    var upscaleLevel by remember { mutableStateOf(UpscaleLevel.from(upscalePrefs.getString("level", null))) }
    var hdrSurfaceEnabled by remember { mutableStateOf(storageManager.isHdrSurfaceEnabled()) }
    var decoderMode by remember { mutableStateOf(storageManager.getPlayerDecoderMode()) }
    var streamPlaybackInfo by remember(streamUrl, serverName) { mutableStateOf(StreamPlaybackInfo(server = serverName)) }
    val useHdrSurface = hdrSurfaceEnabled && videoFilters.isDefault && upscaleLevel == UpscaleLevel.OFF
    var preferBestQualityState by remember(props.preferBestQuality) { mutableStateOf(props.preferBestQuality) }
    LaunchedEffect(upscaleLevel, playerViewRef) {
        lastUpscalerLevel = null
        playerViewRef?.let { applyUpscaler(it, upscaleLevel) }
    }

    LaunchedEffect(videoFilters, playerViewRef) {
        playerViewRef?.let { pv ->
            if (!videoFilters.isDefault || upscaleLevel == UpscaleLevel.OFF) {
                applyVideoEffects(pv, videoFilters)
            }
        }
    }

    // Mini player handoff: start already in NATIVE_EXO with the parked stream so no loader flashes
    val handoff = remember(streamUrl, isTrailerMode) { if (isTrailerMode) null else MiniPlayerManager.peek(anilistId, episode, streamUrl) }
    var engineMode by remember(streamUrl) {
        mutableStateOf(
            if (isDirectStream || handoff != null) PlayerEngineMode.NATIVE_EXO else PlayerEngineMode.SNIFFING
        )
    }

    DisposableEffect(isTrailerMode) {
        onDispose {
            if (isTrailerMode) return@onDispose
            // mini-player handoff: DisposableEffect(streamUrl) below parks or detaches
            if (MiniPlayerManager.freshRequest() != null) return@onDispose
            com.nyyrox.aniverse.service.ActivePlayerHolder.detach()
            val stopIntent = Intent(context, com.nyyrox.aniverse.service.PlayerNotificationService::class.java).apply {
                action = PlayerNotificationService.ACTION_STOP
            }
            try {
                context.startService(stopIntent)
            } catch (_: Exception) {}
        }
    }

    var sniffedStream by remember(streamUrl) { mutableStateOf<SniffedStream?>(handoff?.sniffed) }
    var exoPlayer by remember { mutableStateOf<ExoPlayer?>(handoff?.player) }
    val listenerRefs = remember { mutableListOf<Player.Listener>() }

    val refreshStreamInfo: (ExoPlayer?) -> Unit = { p ->
        val vf = p?.videoFormat
        val af = p?.audioFormat
        val vs = p?.videoSize
        val selV = p?.currentTracks?.groups?.firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.isSelected }?.let { g ->
            (0 until g.length).firstOrNull { g.isTrackSelected(it) }?.let { g.getTrackFormat(it) }
        }
        val selA = p?.currentTracks?.groups?.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }?.let { g ->
            (0 until g.length).firstOrNull { g.isTrackSelected(it) }?.let { g.getTrackFormat(it) }
        }
        val activeV = vf ?: selV
        val activeA = af ?: selA
        val w = vs?.width?.takeIf { it > 0 } ?: activeV?.width?.takeIf { it > 0 } ?: 0
        val h = vs?.height?.takeIf { it > 0 } ?: activeV?.height?.takeIf { it > 0 } ?: 0
        val vCodec = when (activeV?.sampleMimeType?.lowercase(Locale.US)) {
            MimeTypes.VIDEO_DOLBY_VISION -> "DV / HEVC"
            MimeTypes.VIDEO_H265 -> "HEVC"
            MimeTypes.VIDEO_AV1 -> "AV1"
            MimeTypes.VIDEO_H264 -> "H.264"
            MimeTypes.VIDEO_VP9 -> "VP9"
            else -> activeV?.codecs?.substringBefore('.')?.uppercase(Locale.US).orEmpty()
        }
        val aCodec = when (activeA?.sampleMimeType?.lowercase(Locale.US)) {
            MimeTypes.AUDIO_E_AC3_JOC -> "DD+ Atmos"
            MimeTypes.AUDIO_E_AC3 -> "EAC3"
            MimeTypes.AUDIO_TRUEHD -> "TrueHD"
            MimeTypes.AUDIO_DTS_HD -> "DTS-HD"
            MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_EXPRESS -> "DTS"
            MimeTypes.AUDIO_AC3 -> "AC3"
            MimeTypes.AUDIO_OPUS -> "Opus"
            MimeTypes.AUDIO_FLAC -> "FLAC"
            MimeTypes.AUDIO_AAC -> "AAC"
            else -> activeA?.codecs?.uppercase(Locale.US).orEmpty()
        }
        val containerLbl = when {
            activeV?.containerMimeType?.contains("matroska", true) == true || streamUrl.contains(".mkv", true) -> "MKV"
            sniffedStream?.isHls == true || streamUrl.contains(".m3u8", true) -> "HLS"
            else -> "MP4"
        }
        streamPlaybackInfo = StreamPlaybackInfo(
            server = serverName,
            width = w,
            height = h,
            fps = activeV?.frameRate?.takeIf { it > 0f } ?: 0f,
            videoCodec = vCodec,
            colorFormat = detectHdrLabelFromFormat(activeV, props.streamSpecLabel),
            bitDepth = activeV?.colorInfo?.lumaBitdepth?.takeIf { it > 0 }
                ?: if (props.streamSpecLabel.contains("10bit", true) || detectHdrLabelFromFormat(activeV, props.streamSpecLabel) != "SDR") 10 else 8,
            videoBitrateBps = activeV?.bitrate?.takeIf { it > 0 }?.toLong() ?: 0L,
            audioCodec = aCodec,
            audioChannels = activeA?.channelCount?.takeIf { it > 0 } ?: 0,
            audioSampleRateHz = activeA?.sampleRate?.takeIf { it > 0 } ?: 0,
            audioBitrateBps = activeA?.bitrate?.takeIf { it > 0 }?.toLong() ?: 0L,
            container = containerLbl,
            surfaceMode = if (useHdrSurface) "SurfaceView HDR" else "TextureView Shader"
        )
    }

    LaunchedEffect(useHdrSurface, serverName, props.streamSpecLabel, exoPlayer) {
        refreshStreamInfo(exoPlayer)
    }

    LaunchedEffect(exoPlayer, props.watchPartyController) {
        props.watchPartyController?.bindPlayer(exoPlayer)
        exoPlayer?.let { props.onExoPlayerAvailable?.invoke(it) }
    }

    // Playback States
    var isPlaying by remember { mutableStateOf(handoff?.player?.playWhenReady ?: true) }
    val isInPip by remember { MainActivity.isInPipMode }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                val act = context as? ComponentActivity
                val inPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    act?.isInPictureInPictureMode == true
                } else false
                if (!inPip) {
                    exoPlayer?.pause()
                    isPlaying = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    var isBuffering by remember(streamUrl) { mutableStateOf(handoff == null) }
    var hasStartedPlayback by remember(streamUrl) { mutableStateOf(handoff != null) }   // true after the first frame is ready
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedPositionMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var showTimeRemaining by remember { mutableStateOf(false) }
    var isExoLive by remember(streamUrl) { mutableStateOf(false) }
    var isExoSeekable by remember(streamUrl) { mutableStateOf(true) }
    var liveBehindMs by remember(streamUrl) { mutableLongStateOf(0L) }
    val isEffectiveLive = !isTrailerMode && (props.isLiveStream || isExoLive)
    var streamChangeResumeMs by remember { mutableStateOf<Long?>(null) }
    var hasAppliedInitialSeek by remember(episode, streamUrl) { mutableStateOf(false) }
    var resumeToastText by remember(episode, streamUrl) { mutableStateOf<String?>(null) }
    var playbackErrorCode by remember(streamUrl) { mutableStateOf<String?>(null) }
    var playbackErrorInfo by remember(streamUrl) { mutableStateOf<String?>(null) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var fitNotificationText by remember { mutableStateOf<String?>(null) }

    fun notifyFitChange(newMode: Int) {
        resizeMode = newMode
        val label = when (newMode) {
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Fit: Crop / Zoom"
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Fit: Stretch"
            else -> "Fit: Fit to Screen"
        }
        fitNotificationText = label
        scope.launch {
            delay(2000)
            if (fitNotificationText == label) {
                fitNotificationText = null
            }
        }
    }

    // Swipe Gesture Seek States
    var isSwipeSeeking by remember { mutableStateOf(false) }
    var swipeSeekDeltaMs by remember { mutableLongStateOf(0L) }
    var swipeSeekTargetMs by remember { mutableLongStateOf(0L) }

    // Hold for 2X Speed
    var isHolding2x by remember { mutableStateOf(false) }

    // Screen Lock
    var isScreenLocked by remember { mutableStateOf(false) }
    var showUnlockPrompt by remember { mutableStateOf(false) }
    var unlockPromptTimerKey by remember { mutableIntStateOf(0) }

    // Double Tap Seeking
    var doubleTapSide by remember { mutableStateOf<String?>(null) }
    var accumulatedSeekSeconds by remember { mutableIntStateOf(0) }
    var doubleTapTriggerKey by remember { mutableIntStateOf(0) }
    val isSkipActive = doubleTapSide != null || isSwipeSeeking || isScrubbing

    // Auto-hide unlock prompt
    LaunchedEffect(isScreenLocked, showUnlockPrompt, unlockPromptTimerKey) {
        if (isScreenLocked && showUnlockPrompt) {
            delay(3500)
            showUnlockPrompt = false
        }
    }

    // Sleep timer countdown (pauses playback when timer expires)
    LaunchedEffect(sleepTimerMinutes, sleepTimerRemainingSec > 0) {
        if (sleepTimerMinutes > 0 && sleepTimerRemainingSec > 0) {
            while (sleepTimerRemainingSec > 0 && sleepTimerMinutes > 0) {
                delay(1000L)
                if (sleepTimerMinutes <= 0) break
                sleepTimerRemainingSec = (sleepTimerRemainingSec - 1).coerceAtLeast(0)
                if (sleepTimerRemainingSec == 0) {
                    exoPlayer?.pause()
                    isPlaying = false
                    sleepTimerMinutes = 0
                    android.widget.Toast.makeText(context, "Sleep timer paused playback", android.widget.Toast.LENGTH_SHORT).show()
                    break
                }
            }
        }
    }

    var hasShownUnseekableHint by remember(streamUrl) { mutableStateOf(false) }

    // AniSkip, TMDB (TheIntroDB/IntroDB) & Server-Supplied Skip: Intro, Recap & Outro intervals
    var skipIntervals by remember(malId, tmdbId, imdbId, season, episode, serverSkipIntervals) {
        mutableStateOf<List<SkipInterval>>(serverSkipIntervals)
    }
    LaunchedEffect(malId, tmdbId, imdbId, isMovie, isSeries, season, episode, durationMs, serverSkipIntervals, isTrailerMode) {
        if (isTrailerMode) {
            skipIntervals = emptyList()
            return@LaunchedEffect
        }
        val hasServerIntro = serverSkipIntervals.any { it.skipType.contains("intro", ignoreCase = true) || it.skipType.equals("op", ignoreCase = true) }
        val hasServerOutro = serverSkipIntervals.any { it.skipType.contains("outro", ignoreCase = true) || it.skipType.equals("ed", ignoreCase = true) }

        if (hasServerIntro && hasServerOutro) {
            skipIntervals = serverSkipIntervals
            return@LaunchedEffect
        }

        val fetchedIntervals = mutableListOf<SkipInterval>()
        if (malId != null && malId > 0 && episode > 0) {
            val epSec = if (durationMs > 0L) durationMs / 1000L else 0L
            fetchedIntervals += AniSkipRepository.getSkipTimes(malId, episode, epSec)
        }
        if (tmdbId > 0 || !imdbId.isNullOrBlank()) {
            val needTmdb = fetchedIntervals.isEmpty() ||
                fetchedIntervals.none { it.skipType == "op" || it.skipType == "mixed-op" } ||
                fetchedIntervals.none { it.skipType == "ed" || it.skipType == "mixed-ed" }
            if (needTmdb) {
                val tmdbIntervals = TmdbSkipRepository.getSkipTimes(
                    tmdbId = tmdbId,
                    imdbId = imdbId,
                    isTv = isSeries || !isMovie,
                    season = season,
                    episode = episode,
                    durationMs = durationMs
                )
                for (ti in tmdbIntervals) {
                    val normType = ti.skipType.lowercase(Locale.US)
                    val dupIntro = normType == "op" && fetchedIntervals.any { it.skipType == "op" || it.skipType == "mixed-op" }
                    val dupOutro = normType == "ed" && fetchedIntervals.any { it.skipType == "ed" || it.skipType == "mixed-ed" }
                    val dupRecap = normType == "recap" && fetchedIntervals.any { it.skipType == "recap" }
                    if (!dupIntro && !dupOutro && !dupRecap) {
                        fetchedIntervals += ti
                    }
                }
            }
        }

        if (fetchedIntervals.isNotEmpty()) {
            // Merge serverSkipIntervals with fetched intervals: stream server skip takes precedence for matching type
            val merged = mutableListOf<SkipInterval>()
            merged.addAll(serverSkipIntervals)
            for (interval in fetchedIntervals) {
                val t = interval.skipType.lowercase(Locale.US)
                val isIntro = t.contains("op") || t.contains("intro")
                val isOutro = t.contains("ed") || t.contains("outro") || t.contains("credits")
                if (isIntro && hasServerIntro) continue
                if (isOutro && hasServerOutro) continue
                merged.add(interval)
            }
            skipIntervals = merged.sortedBy { it.startTimeMs }
        } else {
            skipIntervals = serverSkipIntervals
        }
    }
    val activeSkipInterval = remember(currentPositionMs, skipIntervals) {
        skipIntervals.firstOrNull { currentPositionMs in it.startTimeMs until it.endTimeMs }
    }

    // Controls visibility
    var showControls by remember { mutableStateOf(handoff != null) }   // visible immediately when adopting
    var controlsTimeoutKey by remember { mutableIntStateOf(0) }
    var isAutoHideTransition by remember { mutableStateOf(false) }
    // No player UI over the loading screen: controls appear once playback actually starts.
    val isInitialLoading = engineMode != PlayerEngineMode.IFRAME_FALLBACK && !hasStartedPlayback
    LaunchedEffect(isInitialLoading) {
        if (isInitialLoading) {
            isAutoHideTransition = false
            showControls = false
        } else {
            isAutoHideTransition = false
            showControls = true
            controlsTimeoutKey++
        }
    }
    LaunchedEffect(showControls) { if (isInitialLoading && showControls) showControls = false }   // ignore taps while loading

    // Track Menus
    var audioTracks by remember { mutableStateOf<List<AudioTrackInfo>>(emptyList()) }
    var qualityTracks by remember { mutableStateOf<List<QualityTrackInfo>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<SubtitleTrackInfo>>(emptyList()) }
    var showCaptionModal by remember { mutableStateOf(false) }
    var showCaptionSettingsModal by remember { mutableStateOf(false) }
    val glassBackdrop = remember { CxHost() }
    val glassCompact = glassBackdrop.hostWidth > 0 && glassBackdrop.hostWidth / context.resources.displayMetrics.density < 560f
    var morphAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    var lastSelectedSubId by remember { mutableStateOf<String?>(null) }
    var preferredSubLabel by remember { mutableStateOf<String?>(null) }
    var preferredSubSource by remember { mutableStateOf<String?>(null) }

    // Caption State & Customization
    var activeLoadedCues by remember(episode, season) { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var activeCuesText by remember(episode, season) { mutableStateOf<String?>(null) }
    var isCaptionsEnabled by remember { mutableStateOf(true) }
    var captionConfig by remember { mutableStateOf(CaptionCustomization()) }
    LaunchedEffect(Unit) {
        CaptionFontManager.init(context)
    }
    LaunchedEffect(captionConfig.fontFamilyName) {
        CaptionFontManager.ensureDownloaded(context, captionConfig.fontFamilyName)
    }
    var captionPlayStatus by remember { mutableStateOf(CaptionPlayStatus.OFF) }
    var activeCaptionTitle by remember { mutableStateOf("Off") }
    var activeLoadedSubtitleUrl by remember(episode, season) { mutableStateOf<String?>(null) }
    var captionErrorText by remember { mutableStateOf<String?>(null) }
    var downloadingSubtitleId by remember { mutableStateOf<String?>(null) }
    var captionSearchQuery by remember(title) { mutableStateOf(title) }
    var isSearchingCaptions by remember { mutableStateOf(false) }
    var searchedSubtitles by remember { mutableStateOf<List<SubtitleTrack>>(emptyList()) }
    var captionSearchMessage by remember { mutableStateOf<String?>(null) }
    var preferredSubLanguage by remember { mutableStateOf("English") }
    var preferredAudioLanguage by remember { mutableStateOf("") }
    var hasUserSelectedAudioInSession by remember(streamUrl) { mutableStateOf(false) }
    var preferredQualityHeight by remember { mutableIntStateOf(0) }
    var tempStepDownMaxHeight by remember(streamUrl) { mutableIntStateOf(0) }
    var userSelectedHlsInStream by remember(streamUrl) { mutableIntStateOf(0) }
    var userChangedGlobalQuality by remember { mutableStateOf(false) }
    var hasLoadedPreferences by remember { mutableStateOf(false) }

    // Chromecast + In-App Wi-Fi Proxy state
    val posterUrl = props.posterUrl ?: nextEpisodeImage
    LaunchedEffect(Unit) { ZenkaiCastManager.init(context) }
    val castState by ZenkaiCastManager.state.collectAsState()
    var showCastSheet by remember { mutableStateOf(false) }
    var wasCastConnected by remember { mutableStateOf(false) }
    var lastCastPositionMs by remember { mutableLongStateOf(0L) }
    val activeCastSubUrl = activeLoadedSubtitleUrl ?: (externalSubtitles + (sniffedStream?.subtitles ?: emptyList())).firstOrNull()?.url
    val currentCastRequestBase = remember(title, episodeTitle, posterUrl, streamUrl, sniffedStream, headers, activeCastSubUrl, activeCaptionTitle, season, episode, isMovie, isSeries, isTrailerMode) {
        val rawUrl = sniffedStream?.streamUrl?.takeIf { it.isNotBlank() } ?: streamUrl
        if (rawUrl.isBlank()) null else CastMediaRequest(
            title = title,
            episodeTitle = when {
                isTrailerMode -> "Trailer"
                isMovie -> episodeTitle
                isSeries -> "S$season · Ep $episode" + (episodeTitle?.takeIf { it.isNotBlank() }?.let { " - $it" } ?: "")
                else -> "Episode $episode" + (episodeTitle?.takeIf { it.isNotBlank() }?.let { " - $it" } ?: "")
            },
            posterUrl = posterUrl,
            rawStreamUrl = rawUrl,
            headers = sniffedStream?.headers?.takeIf { it.isNotEmpty() } ?: headers,
            subtitleUrl = activeCastSubUrl,
            subtitleLabel = activeCaptionTitle.takeIf { it != "Off" } ?: "Subtitles",
            isHls = sniffedStream?.isHls ?: rawUrl.contains(".m3u8", ignoreCase = true),
            positionMs = 0L
        )
    }
    LaunchedEffect(castState.isConnected, castState.positionMs) {
        if (castState.isConnected) {
            wasCastConnected = true
            if (castState.positionMs > 0L) lastCastPositionMs = castState.positionMs
            exoPlayer?.let { p ->
                if (p.playWhenReady || p.isPlaying) p.pause()
            }
        } else if (wasCastConnected) {
            wasCastConnected = false
            if (lastCastPositionMs > 1000L) {
                exoPlayer?.seekTo(lastCastPositionMs)
            }
            lastCastPositionMs = 0L
        }
    }

    // Automatic buffer-triggered quality step-down for slow streams & low-end devices
    var autoLoweredUrls by remember(title, episode, season, serverName) { mutableStateOf<Set<String>>(emptySet()) }
    var unseekableAutoSwitchedUrls by remember(title, episode, season, serverName) { mutableStateOf<Set<String>>(emptySet()) }
    var rebufferTimestamps by remember(streamUrl) { mutableStateOf<List<Long>>(emptyList()) }
    var hasSteppedDownCurrentUrl by remember(streamUrl) { mutableStateOf(false) }
    val latestExternalQualities by rememberUpdatedState(externalQualityTracks)
    val latestQualityTracks by rememberUpdatedState(qualityTracks)
    val latestIsAutoQuality by rememberUpdatedState(isAutoQuality)
    val latestOnSelectQualityTrack by rememberUpdatedState(onSelectQualityTrack)
    val latestOnAutoSwitchQualityTrack by rememberUpdatedState(onAutoSwitchQualityTrack)
    val latestSniffedStream by rememberUpdatedState(sniffedStream)

    fun parseHeightNum(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        val low = text.lowercase(Locale.US)
        if (low.contains("4k") || low.contains("2160")) return 2160
        if (low.contains("1440")) return 1440
        if (low.contains("1080")) return 1080
        if (low.contains("720")) return 720
        if (low.contains("480")) return 480
        if (low.contains("360")) return 360
        return Regex("""(\d{3,4})p""").find(low)?.groupValues?.get(1)?.toIntOrNull()
    }

    LaunchedEffect(isBuffering, hasStartedPlayback) {
        if (isBuffering && hasStartedPlayback) {
            val now = System.currentTimeMillis()
            rebufferTimestamps = (rebufferTimestamps.filter { now - it <= 25_000L } + now)
        }
    }

    LaunchedEffect(isBuffering, isPlaying, exoPlayer, streamUrl, hasSteppedDownCurrentUrl, rebufferTimestamps.size, isAutoQuality, userSelectedHlsInStream) {
        val player = exoPlayer ?: return@LaunchedEffect
        if (!isBuffering || !isPlaying || isTrailerMode || hasSteppedDownCurrentUrl) return@LaunchedEffect
        if (engineMode != PlayerEngineMode.NATIVE_EXO || isPartyGuest) return@LaunchedEffect

        val manualHlsLock = if (latestExternalQualities.isEmpty()) {
            maxOf(userSelectedHlsInStream, preferredQualityHeight)
        } else {
            userSelectedHlsInStream
        }
        if (!shouldAutoSwitchQuality(latestExternalQualities.isNotEmpty(), latestIsAutoQuality, manualHlsLock)) {
            return@LaunchedEffect
        }

        val frequentRebuffers = rebufferTimestamps.size >= 3
        if (!frequentRebuffers) {
            delay(6_500L)
            if (!isBuffering || !player.playWhenReady || hasSteppedDownCurrentUrl) return@LaunchedEffect
            val stillManualHlsLock = if (latestExternalQualities.isEmpty()) {
                maxOf(userSelectedHlsInStream, preferredQualityHeight)
            } else {
                userSelectedHlsInStream
            }
            if (!shouldAutoSwitchQuality(latestExternalQualities.isNotEmpty(), latestIsAutoQuality, stillManualHlsLock)) {
                return@LaunchedEffect
            }
        }

        // Never auto-switch discrete external server/mirror streams down on buffering delays;
        // external mirrors are distinct sources/hosts (switching mirrors mid-watch disrupts playback).
        val hlsTracks = latestQualityTracks
        if (hlsTracks.size > 1) {
            val curH = player.videoSize.height.takeIf { it > 0 }
                ?: hlsTracks.firstOrNull { it.isSelected }?.height
                ?: 1080
            val nextH = when {
                curH > 1080 -> 1080
                curH > 720 -> 720
                curH > 480 -> 480
                else -> 360
            }
            if (nextH < curH) {
                hasSteppedDownCurrentUrl = true
                tempStepDownMaxHeight = nextH
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .setMaxVideoSize(Int.MAX_VALUE, nextH)
                    .build()
                val note = "Buffering · Adjusting quality to ${nextH}p"
                resumeToastText = note
                scope.launch {
                    delay(3200)
                    if (resumeToastText == note) resumeToastText = null
                }
            }
        }
    }
    var selectedSubSeason by remember(season) { mutableIntStateOf(season) }
    var selectedSubEpisode by remember(episode) { mutableIntStateOf(episode) }
    var subSyncMs by remember { mutableLongStateOf(0L) }

    // ── Dialogue Panel ───────────────────────────────────────────────────────
    var showDialoguePanel by remember { mutableStateOf(false) }
    var dialogueSearchQuery by remember { mutableStateOf("") }

    // ── Real-time Translation ─────────────────────────────────────────────────
    // null = off; set to ISO lang code (e.g. "es") to enable translation
    var translationTargetLangCode by remember { mutableStateOf<String?>(null) }
    var translationTargetLangName by remember { mutableStateOf<String?>(null) }
    var translatedCueText by remember { mutableStateOf<String?>(null) }
    var isTranslating by remember { mutableStateOf(false) }
    var lastPrefetchedCueIndex by remember { mutableIntStateOf(-1) }
    var selectedLanguageFilter by remember { mutableStateOf("All") }

    // ── Upload Subtitle File ──────────────────────────────────────────────────
    val uploadSubLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)?.readText() ?: ""
                if (raw.isNotBlank()) {
                    val cues = SubtitleParser.parse(raw)
                    if (cues.isNotEmpty()) {
                        activeLoadedCues = cues
                        activeLoadedSubtitleUrl = "file://$uri"
                        isCaptionsEnabled = true
                        captionPlayStatus = CaptionPlayStatus.PLAYING
                        activeCaptionTitle = "Uploaded File"
                        captionErrorText = null
                        val pos = (currentPositionMs - subSyncMs).coerceAtLeast(0L)
                        val activeCues = findActiveCuesAt(cues, pos)
                        activeCuesText = if (activeCues.isNotEmpty()) activeCues.map { it.text }.distinct().joinToString("\n") else null
                    }
                }
            } catch (_: Exception) {}
        }
    }

    // Load persisted user preferences (audio language, subtitle language, quality, caption styling)
    LaunchedEffect(Unit) {
        try {
            val savedAudio = UserPreferences.getAudioLanguageSync(context)
            if (savedAudio.isNotBlank()) {
                preferredAudioLanguage = savedAudio
            }
            val savedSubLang = UserPreferences.getSubLanguageSync(context)
            if (savedSubLang.isNotBlank()) {
                preferredSubLanguage = savedSubLang
            }
            val savedHeight = UserPreferences.getPreferredQualityHeightSync(context)
            if (savedHeight > 480) {
                preferredQualityHeight = savedHeight
            } else if (savedHeight in 1..480) {
                // Heal stale low-resolution caps left by earlier automatic buffer step-downs
                UserPreferences.savePreferredQuality(context, 0, "Auto")
            }
            val savedConfig = UserPreferences.getCaptionConfig(context).first()
            captionConfig = CaptionCustomization(
                fontSizeSp = savedConfig.fontSizeSp,
                textColor = Color(savedConfig.textColorArgb),
                bgAlpha = savedConfig.bgAlpha,
                hasShadow = savedConfig.hasShadow,
                isBold = savedConfig.isBold,
                hasStroke = savedConfig.hasStroke,
                strokeColor = Color(savedConfig.strokeColorArgb),
                strokeWidth = savedConfig.strokeWidth,
                fontFamilyName = savedConfig.fontFamilyName,
                activePreset = savedConfig.activePreset,
                hasBgBox = savedConfig.hasBgBox,
                bgColor = Color(savedConfig.bgColorArgb),
                isItalic = savedConfig.isItalic,
                isUppercase = savedConfig.isUppercase,
                letterSpacingSp = savedConfig.letterSpacingSp,
                bottomPaddingDp = savedConfig.bottomPaddingDp,
                sizeScale = savedConfig.sizeScale
            )
            isCaptionsEnabled = UserPreferences.getCaptionsEnabled(context).first()
            hasLoadedPreferences = true
        } catch (_: Exception) {
            hasLoadedPreferences = true
        }
    }

    // Persist caption settings changes after initial load
    LaunchedEffect(captionConfig, isCaptionsEnabled, hasLoadedPreferences) {
        if (hasLoadedPreferences) {
            try {
                UserPreferences.saveCaptionsEnabled(context, isCaptionsEnabled)
                UserPreferences.saveCaptionConfig(
                    context = context,
                    fontSizeSp = captionConfig.fontSizeSp,
                    textColorArgb = captionConfig.textColor.toArgb(),
                    bgAlpha = captionConfig.bgAlpha,
                    hasShadow = captionConfig.hasShadow,
                    isBold = captionConfig.isBold,
                    hasStroke = captionConfig.hasStroke,
                    strokeColorArgb = captionConfig.strokeColor.toArgb(),
                    strokeWidth = captionConfig.strokeWidth,
                    fontFamilyName = captionConfig.fontFamilyName,
                    activePreset = captionConfig.activePreset,
                    hasBgBox = captionConfig.hasBgBox,
                    bgColorArgb = captionConfig.bgColor.toArgb(),
                    isItalic = captionConfig.isItalic,
                    isUppercase = captionConfig.isUppercase,
                    letterSpacingSp = captionConfig.letterSpacingSp,
                    bottomPaddingDp = captionConfig.bottomPaddingDp,
                    sizeScale = captionConfig.sizeScale
                )
            } catch (_: Exception) {}
        }
    }

    // Persist subtitle language preference
    LaunchedEffect(preferredSubLanguage, hasLoadedPreferences) {
        if (hasLoadedPreferences && preferredSubLanguage.isNotBlank()) {
            try {
                UserPreferences.saveSubLanguage(context, preferredSubLanguage)
            } catch (_: Exception) {}
        }
    }

    // Persist audio language preference
    LaunchedEffect(preferredAudioLanguage, hasLoadedPreferences) {
        if (hasLoadedPreferences && preferredAudioLanguage.isNotBlank()) {
            try {
                UserPreferences.saveAudioLanguage(context, preferredAudioLanguage)
            } catch (_: Exception) {}
        }
    }

    val partyTargetAudioTrack = props.watchPartyController?.targetAudioTrack?.collectAsState()?.value

    fun applyExoAudioTrack(p: ExoPlayer, track: AudioTrackInfo) {
        try {
            val grp = p.currentTracks.groups.getOrNull(track.groupIndex) ?: return
            val lang = if (track.language.isNotBlank() && track.language != "und") track.language else null
            p.trackSelectionParameters = p.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .setOverrideForType(
                    TrackSelectionOverride(grp.mediaTrackGroup, track.trackIndex)
                )
                .setPreferredAudioLanguage(lang)
                .build()
        } catch (_: Exception) {}
    }

    fun matchPartyAudioTrack(
        tracks: List<AudioTrackInfo>,
        target: com.nyyrox.aniverse.party.AudioTrackRef
    ): AudioTrackInfo? {
        return tracks.firstOrNull {
            com.nyyrox.aniverse.party.PartySync.sameTrack(
                com.nyyrox.aniverse.party.AudioTrackRef(it.label, it.language),
                target
            )
        }
    }

    // Apply preferred audio track when audio tracks become available or preference changes (suppressed when WatchParty Host controls audio)
    LaunchedEffect(preferredAudioLanguage, audioTracks, hasUserSelectedAudioInSession, isPartyGuest, partyTargetAudioTrack) {
        val p = exoPlayer ?: return@LaunchedEffect
        val partyCtrl = props.watchPartyController
        if (partyCtrl != null && partyTargetAudioTrack != null && (!partyCtrl.isHost || !partyCtrl.hostOnly.value)) {
            val hostMatch = matchPartyAudioTrack(audioTracks, partyTargetAudioTrack)
            if (hostMatch != null && !hostMatch.isSelected) {
                applyExoAudioTrack(p, hostMatch)
                audioTracks = audioTracks.map {
                    it.copy(isSelected = it.groupIndex == hostMatch.groupIndex && it.trackIndex == hostMatch.trackIndex)
                }
                onActiveAudioTracksState?.invoke(hostMatch, audioTracks.size > 1)
            }
            return@LaunchedEffect
        }
        if (isPartyGuest) return@LaunchedEffect
        if (!hasUserSelectedAudioInSession && preferredAudioLanguage.isNotBlank() && audioTracks.isNotEmpty()) {
            val matching = audioTracks.filter {
                it.language.equals(preferredAudioLanguage, ignoreCase = true) ||
                it.label.equals(preferredAudioLanguage, ignoreCase = true) ||
                it.label.contains(preferredAudioLanguage, ignoreCase = true)
            }
            val targetAudio = matching.maxByOrNull {
                scoreAudioTrackFormatRank(it.sampleMimeType, it.channelCount, it.isSupported)
            }
            if (targetAudio != null && !targetAudio.isSelected) {
                applyExoAudioTrack(p, targetAudio)
            }
        }
    }

    // Persist quality preference only when user explicitly changed it
    LaunchedEffect(preferredQualityHeight, hasLoadedPreferences, userChangedGlobalQuality) {
        if (hasLoadedPreferences && userChangedGlobalQuality) {
            try {
                val label = if (preferredQualityHeight > 0) "${preferredQualityHeight}p" else "Auto"
                UserPreferences.savePreferredQuality(context, preferredQualityHeight.coerceAtLeast(0), label)
            } catch (_: Exception) {}
        }
    }

    // Auto-load / Auto-download matching subtitles whenever episode, season, or externalSubtitles update
    LaunchedEffect(episode, season, externalSubtitles) {
        if (!isCaptionsEnabled) {
            activeLoadedCues = emptyList()
            activeLoadedSubtitleUrl = null
            activeCuesText = null
            captionPlayStatus = CaptionPlayStatus.OFF
            return@LaunchedEffect
        }

        // 1. Clear stale cues from previous episode
        activeLoadedCues = emptyList()
        activeLoadedSubtitleUrl = null
        activeCuesText = null
        captionErrorText = null

        // Sync modal pickers to match current episode
        selectedSubSeason = season
        selectedSubEpisode = episode

        // 2. Find best candidate from externalSubtitles (strictly prioritizing active server captions first) or fetch directly
        val activeServer = serverName.lowercase(Locale.US)
        fun isActiveServerSub(tr: SubtitleTrack): Boolean {
            val s = tr.source.lowercase(Locale.US)
            if (s == "opensubtitles" || s.isBlank()) return false
            return (activeServer.isNotBlank() && s.contains(activeServer)) ||
                s == "downloaded" || s.startsWith("direct") || s == "moviebox" ||
                s == "flixcloud" || s == "acdn" || s == "anikoto" || s == "megaplay" || s == "vidstream" ||
                s == "hdhub4u" || s == "moviesdrive" || s == "bollyflix" || s == "rogmovies" ||
                s == "uhdmovies" || s == "4khdhub" || s == "streamplay" || s == "dudefilms"
        }
        fun matchesLang(tr: SubtitleTrack, lang: String): Boolean =
            tr.language.equals(lang, ignoreCase = true) || tr.label.contains(lang, ignoreCase = true)

        fun pickPrioritySub(list: List<SubtitleTrack>): SubtitleTrack? {
            val userLabel = preferredSubLabel?.trim().orEmpty()
            val userSource = preferredSubSource?.trim().orEmpty()
            if (userLabel.isNotBlank()) {
                list.firstOrNull {
                    it.label.equals(userLabel, ignoreCase = true) &&
                        (userSource.isBlank() || it.source.equals(userSource, ignoreCase = true))
                }?.let { return it }
                list.firstOrNull { it.label.equals(userLabel, ignoreCase = true) }?.let { return it }
                if (userSource.isNotBlank()) {
                    list.firstOrNull {
                        matchesLang(it, preferredSubLanguage) && it.source.equals(userSource, ignoreCase = true)
                    }?.let { return it }
                }
            }
            return list.firstOrNull { activeServer.isNotBlank() && it.source.lowercase(Locale.US).contains(activeServer) && matchesLang(it, preferredSubLanguage) }
                ?: list.firstOrNull { isActiveServerSub(it) && matchesLang(it, preferredSubLanguage) }
                ?: list.firstOrNull { activeServer.isNotBlank() && it.source.lowercase(Locale.US).contains(activeServer) && matchesLang(it, "English") }
                ?: list.firstOrNull { isActiveServerSub(it) && matchesLang(it, "English") }
                ?: list.firstOrNull { activeServer.isNotBlank() && it.source.lowercase(Locale.US).contains(activeServer) }
                ?: list.firstOrNull { isActiveServerSub(it) }
                ?: list.firstOrNull { matchesLang(it, preferredSubLanguage) }
                ?: list.firstOrNull { matchesLang(it, "English") }
                ?: list.firstOrNull()
        }

        var candidateTrack = pickPrioritySub(externalSubtitles)

        if (!isTrailerMode && candidateTrack == null && (anilistId > 0 || tmdbId > 0 || title.isNotBlank())) {
            captionPlayStatus = CaptionPlayStatus.DOWNLOADING
            try {
                val fetched = SubtitleRepository.fetchAllSubtitles(
                    anilistId = anilistId,
                    title = title,
                    episode = episode,
                    season = season,
                    isMovie = isMovie,
                    audio = if (isDub) "dub" else "sub",
                    activeServerName = serverName,
                    tmdbId = tmdbId,
                    imdbId = imdbId
                )
                candidateTrack = pickPrioritySub(fetched)
            } catch (_: Exception) {}
        }

        if (candidateTrack != null) {
            captionPlayStatus = CaptionPlayStatus.DOWNLOADING
            downloadingSubtitleId = candidateTrack.id

            val dlResult = SubtitleRepository.downloadSubtitleFile(context, candidateTrack)
            dlResult.onSuccess { file ->
                try {
                    val raw = file.readText(Charsets.UTF_8)
                    val cues = SubtitleParser.parse(raw)
                    if (cues.isNotEmpty()) {
                        activeLoadedCues = cues
                        activeLoadedSubtitleUrl = candidateTrack.url
                        activeCaptionTitle = candidateTrack.label
                        captionPlayStatus = CaptionPlayStatus.PLAYING
                        captionErrorText = null
                        val pos = (currentPositionMs - subSyncMs).coerceAtLeast(0L)
                        val activeCues = findActiveCuesAt(cues, pos)
                        activeCuesText = if (activeCues.isNotEmpty()) activeCues.map { it.text }.distinct().joinToString("\n") else null
                    } else {
                        captionPlayStatus = CaptionPlayStatus.ERROR
                        captionErrorText = "No subtitle dialogue found in file"
                    }
                } catch (e: Exception) {
                    captionPlayStatus = CaptionPlayStatus.ERROR
                    captionErrorText = if (isMovie) "Failed to parse subtitles" else "Failed to parse subtitles for Ep $episode"
                } finally {
                    downloadingSubtitleId = null
                }
            }.onFailure { err ->
                captionPlayStatus = CaptionPlayStatus.ERROR
                captionErrorText = err.message ?: if (isMovie) "Failed to download subtitles" else "Failed to download subtitles for Ep $episode"
                downloadingSubtitleId = null
            }
        } else {
            captionPlayStatus = CaptionPlayStatus.OFF
        }
    }

    // ── Real-time & Lookahead Translation: instant 0ms retrieval with prefetch ──
    LaunchedEffect(activeCuesText, translationTargetLangCode) {
        val code = translationTargetLangCode
        val raw = activeCuesText
        if (code == null || raw == null) {
            translatedCueText = null
            isTranslating = false
            return@LaunchedEffect
        }
        // 1. Instant Cache Check (0ms latency, zero delay!)
        val cached = TranslationService.getCached(raw, code)
        if (cached != null) {
            translatedCueText = cached
            isTranslating = false
        } else {
            // 2. Cache miss (e.g. user jumped to a new position)
            isTranslating = true
            translatedCueText = TranslationService.translate(raw, code) ?: raw
            isTranslating = false
        }
    }

    // Pre-fetch lookahead as soon as translation language is selected or subtitles loaded
    LaunchedEffect(translationTargetLangCode, activeLoadedCues) {
        val code = translationTargetLangCode
        if (code != null && activeLoadedCues.isNotEmpty()) {
            val pos = (currentPositionMs - subSyncMs).coerceAtLeast(0L)
            val currentCueIdx = findCueIndexAt(activeLoadedCues, pos).coerceAtLeast(0)
            lastPrefetchedCueIndex = currentCueIdx
            scope.launch(Dispatchers.IO) {
                TranslationService.prefetchUpcomingCues(
                    cues = activeLoadedCues,
                    currentIndex = currentCueIdx,
                    lookaheadCount = 6,
                    targetLangCode = code
                )
            }
        }
    }

    // Double-tap visual feedback
    var doubleTapFeedback by remember { mutableStateOf<String?>(null) }

    // Volume & Brightness HUD & Gesture States
    val activity = remember(context) { PlayerGesturePlugin.findActivity(context) }
    var currentVolumeFraction by remember { mutableFloatStateOf(PlayerGesturePlugin.getVolumeFraction(context)) }
    var currentBrightnessFraction by remember { mutableFloatStateOf(PlayerGesturePlugin.getBrightnessFraction(activity)) }
    var showVolumeHud by remember { mutableStateOf(false) }
    var showBrightnessHud by remember { mutableStateOf(false) }
    var isInteractingVolume by remember { mutableStateOf(false) }
    var isInteractingBrightness by remember { mutableStateOf(false) }
    var hudResetTrigger by remember { mutableIntStateOf(0) }

    // Auto-hide Volume & Brightness HUDs after 1.5 seconds
    LaunchedEffect(hudResetTrigger, showVolumeHud, showBrightnessHud) {
        if (showVolumeHud || showBrightnessHud) {
            delay(1500)
            showVolumeHud = false
            showBrightnessHud = false
        }
    }

    // Hardware Volume Button & Broadcast Receiver listener
    DisposableEffect(context) {
        PlayerGesturePlugin.VolumeNotifier.isPlayerActive = true
        PlayerGesturePlugin.VolumeNotifier.onVolumeChanged = { newVol ->
            currentVolumeFraction = newVol
            showVolumeHud = true
            showBrightnessHud = false
            hudResetTrigger++
        }

        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == "android.media.VOLUME_CHANGED_ACTION") {
                    val vol = PlayerGesturePlugin.getVolumeFraction(context)
                    currentVolumeFraction = vol
                    showVolumeHud = true
                    showBrightnessHud = false
                    hudResetTrigger++
                }
            }
        }
        context.registerReceiver(receiver, filter)

        onDispose {
            PlayerGesturePlugin.VolumeNotifier.isPlayerActive = false
            PlayerGesturePlugin.VolumeNotifier.onVolumeChanged = null
            (context as? ComponentActivity)?.let { act ->
                MainActivity.updatePipParams(act, false)
            }
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(isPlaying, isTrailerMode) {
        (context as? ComponentActivity)?.let { act ->
            val vSize = exoPlayer?.videoSize
            val rat = if (vSize != null && vSize.width > 0 && vSize.height > 0) {
                android.util.Rational(vSize.width, vSize.height)
            } else {
                android.util.Rational(16, 9)
            }
            MainActivity.updatePipParams(act, isPlaying && !isTrailerMode, rat)
        }
    }

    LaunchedEffect(isInPip) {
        if (isInPip) {
            showControls = false
            // Keep playing when entering PiP
            exoPlayer?.playWhenReady = true
            isPlaying = true
        } else {
            val act = context as? ComponentActivity
            if (act != null && act.isFinishing) {
                exoPlayer?.pause()
                isPlaying = false
            } else {
                // Smoothly continue playback when coming back from PiP
                exoPlayer?.playWhenReady = true
                isPlaying = true
            }
        }
    }

    // Auto-hide controls after user configured timeout (suppressed during active skip/seek/scrub)
    LaunchedEffect(showControls, controlsTimeoutKey, isPlaying, playerCustomization.glass.autoHideTimeoutSeconds, isSkipActive) {
        val timeoutSec = playerCustomization.glass.autoHideTimeoutSeconds
        if (showControls && isPlaying && timeoutSec > 0 && !isSkipActive) {
            delay(timeoutSec * 1000L)
            isAutoHideTransition = true
            showControls = false
        }
    }

    // Stream Sniffer for Embed URLs
    LaunchedEffect(streamUrl, externalAudioUrl, isChunkedAdaptiveVideo) {
        if (streamUrl.isBlank()) {
            isBuffering = false
            return@LaunchedEffect
        }
        if (currentPositionMs > 1000L && streamChangeResumeMs == null) {
            streamChangeResumeMs = currentPositionMs
        }
        // Mini player handoff: same episode/stream already playing -> adopt it, skip sniffing
        if (!isTrailerMode) {
            MiniPlayerManager.peek(anilistId, episode, streamUrl)?.let { reuse ->
                engineMode = PlayerEngineMode.NATIVE_EXO
                sniffedStream = reuse.sniffed
                return@LaunchedEffect
            }
        }
        // Stop previous server playback immediately
        exoPlayer?.let { p ->
            p.pause()
            p.stop()
            p.clearMediaItems()
        }

        if (isDirectStream) {
            engineMode = PlayerEngineMode.NATIVE_EXO
            sniffedStream = SniffedStream(
                streamUrl = streamUrl,
                isHls = props.isHls || streamUrl.contains(".m3u8", ignoreCase = true),
                headers = headers,
                subtitles = externalSubtitles
            )
        } else {
            // Sniff stream for native ExoPlayer playback
            engineMode = PlayerEngineMode.SNIFFING
            val sniffed = StreamSniffer.sniff(context, streamUrl)
            if (sniffed != null) {
                sniffedStream = sniffed
                engineMode = PlayerEngineMode.NATIVE_EXO
            } else {
                // Gracefully fallback to Iframe player without jumping servers during URL extraction
                engineMode = PlayerEngineMode.IFRAME_FALLBACK
            }
        }
    }

    // Stop ExoPlayer when switched away from NATIVE_EXO
    LaunchedEffect(engineMode) {
        if (engineMode != PlayerEngineMode.NATIVE_EXO) {
            exoPlayer?.let { p ->
                p.pause()
                p.stop()
                p.clearMediaItems()
            }
        }
    }

    // Initialize ExoPlayer when NATIVE_EXO is active
    LaunchedEffect(engineMode, sniffedStream, externalAudioUrl, externalAudioUserAgent, externalAudioTrackOnly, isChunkedAdaptiveVideo, decoderMode) {
        if (engineMode == PlayerEngineMode.NATIVE_EXO && sniffedStream != null && sniffedStream?.streamUrl?.isNotBlank() == true) {
            val adopted = if (isTrailerMode) null else MiniPlayerManager.claim(anilistId, episode, streamUrl)
            if (adopted == null) {
                exoPlayer?.release()
                listenerRefs.clear()
            }

            val stream = sniffedStream ?: return@LaunchedEffect
            val streamHost = try { Uri.parse(stream.streamUrl).host.orEmpty() } catch (_: Exception) { "" }
            val embedUri = try { Uri.parse(streamUrl) } catch (_: Exception) { null }
            val embedHost = embedUri?.host.orEmpty()
            val isVidnestStream = embedHost.contains("vidnest") || streamHost.contains("vidnest") || stream.streamUrl.contains("vidnest") || streamUrl.contains("vidnest")
            val isMegaplayStream = embedHost.contains("megaplay") || streamHost.contains("megaplay") || stream.streamUrl.contains("megaplay") || streamUrl.contains("megaplay")
            val isLocalProxy = streamHost == "127.0.0.1" || streamHost == "localhost"
            val isMovieBoxStream = streamHost.contains("hakunaymatata") || streamHost.contains("aoneroom") ||
                    streamUrl.contains("hakunaymatata") || streamUrl.contains("aoneroom") ||
                    stream.streamUrl.contains("hakunaymatata") || stream.streamUrl.contains("aoneroom")
            val explicitReferer = headers["Referer"] ?: stream.headers["Referer"]
            val hasWebMbReferer = !explicitReferer.isNullOrBlank() && (
                    explicitReferer.contains("123moviesfree", ignoreCase = true) ||
                    explicitReferer.contains("sflix", ignoreCase = true) ||
                    explicitReferer.contains("aoneroom", ignoreCase = true) ||
                    explicitReferer.contains("fmoviesunblocked", ignoreCase = true) ||
                    explicitReferer.contains("movieboxonline", ignoreCase = true)
            )
            val isWebMb = isMovieBoxStream && (
                    hasWebMbReferer ||
                    streamHost.contains("bcdnxw") || streamHost.contains("hakunaymatata.com/bt") ||
                    streamUrl.contains("bcdnxw") || streamUrl.contains("hakunaymatata.com/bt") ||
                    stream.streamUrl.contains("bcdnxw") || stream.streamUrl.contains("hakunaymatata.com/bt") ||
                    streamHost.contains("123moviesfree") || streamHost.contains("sflix")
            )
            val isNativeMb = isMovieBoxStream && !isWebMb

            val effectiveHeaders = stream.headers.toMutableMap()
            effectiveHeaders.putAll(headers)
            effectiveHeaders.keys.filter { it.equals("range", ignoreCase = true) }.toList().forEach { effectiveHeaders.remove(it) }
            if (isTrailerMode) {
                effectiveHeaders.clear()
                headers.forEach { (k, v) -> if (v.isNotBlank() && !k.equals("range", ignoreCase = true)) effectiveHeaders[k] = v }
            } else if (isNativeMb) {
                // Native Mobile MovieBox CDN: MUST have ExoPlayer User-Agent and NO Referer/Origin to avoid 428/429
                effectiveHeaders["User-Agent"] = "ExoPlayerLib/2.19.1"
                effectiveHeaders.remove("Referer")
                effectiveHeaders.remove("Origin")
            } else if (isMovieBoxStream && effectiveHeaders.containsKey("Referer") && !effectiveHeaders["Referer"].isNullOrBlank()) {
                // Web CDN mirror (MovieBox web): preserve active Referer & remove Origin
                effectiveHeaders["User-Agent"] = headers["User-Agent"] ?: stream.headers["User-Agent"] ?: StreamSniffer.TARGET_UA
                effectiveHeaders.remove("Origin")
            } else if (isWebMb) {
                // Web CDN mirror (series like Peaky Blinders & One Piece): MUST have browser User-Agent AND active Referer to avoid 428/429
                effectiveHeaders["User-Agent"] = headers["User-Agent"] ?: stream.headers["User-Agent"] ?: StreamSniffer.TARGET_UA
                effectiveHeaders["Referer"] = headers["Referer"] ?: stream.headers["Referer"] ?: "https://123moviesfree.club/"
                effectiveHeaders.remove("Origin")
            } else if (isLocalProxy) {
                // Already proxied through StreamProxyServer
            } else if (isVidnestStream) {
                if (!effectiveHeaders.containsKey("Referer")) effectiveHeaders["Referer"] = "https://vidnest.fun/"
                if (!effectiveHeaders.containsKey("Origin")) effectiveHeaders["Origin"] = "https://vidnest.fun"
            } else if (isMegaplayStream) {
                if (!effectiveHeaders.containsKey("Referer")) effectiveHeaders["Referer"] = "https://megaplay.buzz/"
                if (!effectiveHeaders.containsKey("Origin")) effectiveHeaders["Origin"] = "https://megaplay.buzz"
            } else {
                if (effectiveHeaders.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                    effectiveHeaders["User-Agent"] = headers["User-Agent"] ?: stream.headers["User-Agent"] ?: StreamSniffer.TARGET_UA
                }
                // Never invent synthetic Referer/Origin on direct streams (debrid/extensions/CDNs often reject unknown Origin);
                // only add them when loading an embed URL through StreamSniffer (!isDirectStream).
                if (!isDirectStream) {
                    if (effectiveHeaders.keys.none { it.equals("Referer", ignoreCase = true) }) {
                        effectiveHeaders["Referer"] = if (embedHost.isNotBlank()) "https://$embedHost/" else if (streamHost.isNotBlank()) "https://$streamHost/" else "https://vidnest.fun/"
                    }
                    if (effectiveHeaders.keys.none { it.equals("Origin", ignoreCase = true) }) {
                        effectiveHeaders["Origin"] = if (embedHost.isNotBlank()) "https://$embedHost" else if (streamHost.isNotBlank()) "https://$streamHost" else "https://vidnest.fun"
                    }
                } else {
                    if (effectiveHeaders.keys.none { it.equals("Referer", ignoreCase = true) }) {
                        effectiveHeaders.remove("Origin")
                    }
                }
            }

            val rawPlayUrl = stream.streamUrl
            val isLocalRaw = rawPlayUrl.startsWith("/") ||
                rawPlayUrl.startsWith("file://") ||
                rawPlayUrl.startsWith("content://", ignoreCase = true)
            val isProxyRaw = rawPlayUrl.startsWith("http://127.0.0.1") || rawPlayUrl.startsWith("http://localhost")
            val isGoogleUserContent = !isLocalRaw && !isProxyRaw && rawPlayUrl.contains("googleusercontent.com", ignoreCase = true)
            val isUnseekableRemote = if (!isLocalRaw && !isProxyRaw && !props.isLiveStream && !props.isHls && !stream.isHls && (!props.isSeekable || isGoogleUserContent)) {
                // Non-blocking non-zero Range verification (bytes=1024-1279):
                // keep full MKV Cues seeking enabled unless upstream explicitly ignores Range with 200 OK & no Content-Range.
                val supportsRange = kotlinx.coroutines.withTimeoutOrNull(2600L) {
                    kotlinx.coroutines.withContext(Dispatchers.IO) {
                        runCatching {
                            val probeReq = okhttp3.Request.Builder()
                                .url(rawPlayUrl)
                                .header("Range", "bytes=1024-1279")
                                .header("Accept-Encoding", "identity")
                                .apply {
                                    effectiveHeaders.forEach { (k, v) ->
                                        if (!k.equals("range", true) && !k.equals("accept-encoding", true) && v.isNotBlank()) {
                                            header(k, v)
                                        }
                                    }
                                }
                                .build()
                            ZenkaiPlayerEngine.sharedOkHttpClient.newCall(probeReq).execute().use { resp ->
                                val hasRange = resp.code == 206 ||
                                    resp.header("Content-Range").orEmpty().startsWith("bytes", ignoreCase = true) ||
                                    resp.header("Accept-Ranges").equals("bytes", ignoreCase = true)
                                when {
                                    hasRange -> true
                                    resp.code == 200 -> false
                                    else -> true
                                }
                            }
                        }.getOrDefault(true)
                    }
                } ?: true
                !supportsRange
            } else {
                false
            }
            val dataSourceFactory = ZenkaiPlayerEngine.createDataSourceFactory(
                context = context,
                headers = effectiveHeaders,
                userAgent = ZenkaiPlayerEngine.headerIgnoreCase(effectiveHeaders, "User-Agent") ?: StreamSniffer.TARGET_UA,
                useCache = !isLocalRaw && !isTrailerMode && !isProxyRaw && !props.isLiveStream && !props.isDash && props.drmScheme.isNullOrBlank()
            )
            val extractorsFactory = ZenkaiPlayerEngine.createExtractorsFactory(
                disableMatroskaCueSeek = isUnseekableRemote
            )

            // CloudStream-tuned LoadControl + live-edge low-latency buffer thresholds when playing live streams
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ if (props.isLiveStream) 6_000 else 20_000,
                    /* maxBufferMs = */ if (props.isLiveStream) 25_000 else 60_000,
                    /* bufferForPlaybackMs = */ if (props.isLiveStream) 750 else 1_500,
                    /* bufferForPlaybackAfterRebufferMs = */ if (props.isLiveStream) 1_500 else 3_000
                )
                .setPrioritizeTimeOverSizeThresholds(true)
                .setBackBuffer(if (props.isLiveStream) 5_000 else 30_000, !props.isLiveStream)
                .build()

            val renderersFactory = ZenkaiPlayerEngine.createRenderersFactory(
                context = context,
                decoderMode = decoderMode
            )
            val bandwidthMeter = DefaultBandwidthMeter.Builder(context)
                .setInitialBitrateEstimate(8_000_000L)
                .build()
            val mediaSourceFactory = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
            val player = adopted?.player ?: ExoPlayer.Builder(context, renderersFactory)
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(loadControl)
                .setBandwidthMeter(bandwidthMeter)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    true
                )
                .setSeekParameters(SeekParameters(300_000L, 300_000L))
                .build()
            if (adopted != null) hasAppliedInitialSeek = true // keep adopted position, don't re-seek to saved pos

            val allSubs = (externalSubtitles + stream.subtitles).distinctBy { it.url }
            val subtitleConfigs = allSubs.map { sub ->
                val mimeType = when {
                    sub.url.contains(".srt", ignoreCase = true) -> MimeTypes.APPLICATION_SUBRIP
                    sub.url.contains(".ass", ignoreCase = true) || sub.url.contains(".ssa", ignoreCase = true) -> MimeTypes.TEXT_SSA
                    else -> MimeTypes.TEXT_VTT
                }
                val subUri = if (sub.url.startsWith("/")) {
                    Uri.fromFile(java.io.File(sub.url))
                } else {
                    Uri.parse(sub.url)
                }
                MediaItem.SubtitleConfiguration.Builder(subUri)
                    .setMimeType(mimeType)
                    .setLanguage(sub.language)
                    .setLabel(sub.label)
                    .setSelectionFlags(if (sub.isDefault) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }

            // Playback: Direct OS-level requests (no browser CORS in native Android). Direct MP4 & HLS connect natively with headers and single-hop proxy fallback.
            val playUrl = stream.streamUrl
            val isContentUri = playUrl.startsWith("content://", ignoreCase = true)
            val isLocalFile = playUrl.startsWith("/") || playUrl.startsWith("file://") || isContentUri
            val isAlreadyProxy = playUrl.startsWith("http://127.0.0.1") || playUrl.startsWith("http://localhost")
            val cleanPlayUrl = playUrl.substringBefore("?")
            val isDashStream = props.isDash || cleanPlayUrl.endsWith(".mpd", ignoreCase = true) || playUrl.contains(".mpd", ignoreCase = true)
            val isRtspStream = playUrl.startsWith("rtsp://", ignoreCase = true)
            val hasDrm = !props.drmScheme.isNullOrBlank()
            val isHlsStream = !isDashStream && (props.isHls || stream.isHls || playUrl.contains(".m3u8", ignoreCase = true))
            val isMp4Stream = !isHlsStream && !isDashStream && !isRtspStream
            val useProxyForStream = !isDashStream && !isRtspStream && !hasDrm && (props.useStreamProxy || (!isDirectStream && !isMp4Stream))
            val finalPlayUrl = if (isLocalFile || isAlreadyProxy || isTrailerMode || (!useProxyForStream && (isDirectStream || isMp4Stream || isDashStream || isRtspStream || hasDrm))) {
                playUrl
            } else {
                val hlsHeaders = if (isHlsStream) effectiveHeaders + ("X-Is-Hls" to "1") else effectiveHeaders
                StreamProxyServer.buildProxyUrl(playUrl, hlsHeaders)
            }
            var triedDirectTransport = !isLocalFile && !isTrailerMode &&
                !finalPlayUrl.startsWith("http://127.0.0.1") && !finalPlayUrl.startsWith("http://localhost")
            var triedProxyTransport = !isLocalFile && !isTrailerMode &&
                (finalPlayUrl.startsWith("http://127.0.0.1") || finalPlayUrl.startsWith("http://localhost"))
            var liveSameUrlRetries = 0
            var liveReadySinceMs = 0L
            val mediaUri = when {
                isContentUri -> Uri.parse(playUrl)
                isLocalFile -> {
                    val cleanPath = playUrl.removePrefix("file://")
                    Uri.fromFile(java.io.File(cleanPath))
                }
                else -> Uri.parse(finalPlayUrl)
            }

            val mediaItemBuilder = MediaItem.Builder().setUri(mediaUri)
            if (isDashStream) {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            } else if (cleanPlayUrl.endsWith(".ts", ignoreCase = true)) {
                mediaItemBuilder.setMimeType(MimeTypes.VIDEO_MP2T)
            } else if (cleanPlayUrl.endsWith(".mkv", ignoreCase = true) || playUrl.contains(".mkv", ignoreCase = true)) {
                mediaItemBuilder.setMimeType(MimeTypes.VIDEO_MATROSKA)
            } else if (!isHlsStream && (cleanPlayUrl.endsWith(".mp4", ignoreCase = true) || playUrl.contains(".mp4", ignoreCase = true))) {
                mediaItemBuilder.setMimeType(MimeTypes.VIDEO_MP4)
            } else if (isHlsStream) {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            if (props.drmScheme.equals("widevine", ignoreCase = true) && !props.drmLicenseUrl.isNullOrBlank()) {
                mediaItemBuilder.setDrmConfiguration(
                    MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
                        .setLicenseUri(props.drmLicenseUrl)
                        .apply { if (props.drmHeaders.isNotEmpty()) setLicenseRequestHeaders(props.drmHeaders) }
                        .build()
                )
            } else if (props.drmScheme.equals("playready", ignoreCase = true) && !props.drmLicenseUrl.isNullOrBlank()) {
                mediaItemBuilder.setDrmConfiguration(
                    MediaItem.DrmConfiguration.Builder(C.PLAYREADY_UUID)
                        .setLicenseUri(props.drmLicenseUrl)
                        .apply { if (props.drmHeaders.isNotEmpty()) setLicenseRequestHeaders(props.drmHeaders) }
                        .build()
                )
            }
            if (subtitleConfigs.isNotEmpty()) {
                mediaItemBuilder.setSubtitleConfigurations(subtitleConfigs)
            }
            val mediaArtist = when {
                isTrailerMode -> "Trailer"
                isMovie -> episodeTitle?.takeIf {
                    it.isNotBlank() && !it.equals("Episode 1", ignoreCase = true) && !it.equals(title, ignoreCase = true)
                } ?: "Movie"
                isSeries -> "S$season · Ep $episode" + (episodeTitle?.takeIf { it.isNotBlank() }?.let { " - $it" } ?: "")
                else -> "Episode $episode" + (episodeTitle?.let { " - $it" } ?: "")
            }
            val mediaMetadata = androidx.media3.common.MediaMetadata.Builder()
                .setTitle(title)
                .setDisplayTitle(title)
                .setArtist(mediaArtist)
                .setArtworkUri(nextEpisodeImage?.let { Uri.parse(it) })
                .build()
            mediaItemBuilder.setMediaMetadata(mediaMetadata)
            val mediaItem = mediaItemBuilder.build()
            if (!isTrailerMode) {
                val lanSubs = allSubs.map { sub ->
                    NowPlayingSubtitle(
                        id = sub.id,
                        label = sub.label,
                        language = sub.language,
                        url = sub.url,
                        source = sub.source.orEmpty()
                    )
                }
                val lanStreams = props.externalQualityTracks.mapNotNull { q ->
                    val sUrl = q.streamUrl?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    NowPlayingStreamOption(
                        quality = q.label,
                        url = sUrl,
                        format = if (sUrl.contains(".m3u8", ignoreCase = true)) "hls" else "mp4",
                        headers = effectiveHeaders,
                        sizeLabel = q.sizeLabel
                    )
                }.ifEmpty {
                    listOf(
                        NowPlayingStreamOption(
                            quality = props.streamSpecLabel.ifBlank { "Auto" },
                            url = playUrl,
                            format = if (isHlsStream) "hls" else "mp4",
                            headers = effectiveHeaders
                        )
                    )
                }
                val detectedMediaType = when {
                    isMovie -> "movie"
                    isSeries -> "tv"
                    props.anilistId > 0 -> "anime"
                    else -> "movie"
                }
                StreamProxyServer.setNowPlaying(
                    NowPlayingState(
                        title = title,
                        episodeTitle = mediaArtist,
                        posterUrl = posterUrl,
                        rawStreamUrl = playUrl,
                        headers = effectiveHeaders,
                        subtitleUrl = allSubs.firstOrNull()?.url,
                        isHls = isHlsStream,
                        isLocal = isLocalFile,
                        subtitles = lanSubs,
                        streams = lanStreams,
                        tmdbId = props.tmdbId.takeIf { it > 0 },
                        anilistId = props.anilistId.takeIf { it > 0 },
                        audioMode = if (props.isDub) "dub" else "sub",
                        mediaType = detectedMediaType,
                        season = props.season,
                        episode = props.episode,
                        serverId = props.serverName
                    )
                )
                if (ZenkaiCastManager.state.value.isConnected) {
                    ZenkaiCastManager.castCurrentMedia(
                        context = context,
                        media = CastMediaRequest(
                            title = title,
                            episodeTitle = mediaArtist,
                            posterUrl = posterUrl,
                            rawStreamUrl = playUrl,
                            headers = effectiveHeaders,
                            subtitleUrl = allSubs.firstOrNull()?.url,
                            subtitleLabel = activeCaptionTitle.takeIf { it != "Off" } ?: "Subtitles",
                            isHls = isHlsStream,
                            positionMs = streamChangeResumeMs ?: if (!hasAppliedInitialSeek) initialTimeMs else 0L
                        )
                    )
                }
            }

            val clearKeyDrmProvider: androidx.media3.exoplayer.drm.DrmSessionManagerProvider? =
                if (props.drmScheme.equals("clearkey", ignoreCase = true) &&
                    !props.drmKeyId.isNullOrBlank() && !props.drmKey.isNullOrBlank()
                ) {
                    val jwkJson = ZenkaiPlayerEngine.buildClearKeyJwkJson(props.drmKeyId, props.drmKey)
                    val callback = androidx.media3.exoplayer.drm.LocalMediaDrmCallback(jwkJson.toByteArray(Charsets.UTF_8))
                    androidx.media3.exoplayer.drm.DrmSessionManagerProvider {
                        androidx.media3.exoplayer.drm.DefaultDrmSessionManager.Builder()
                            .setUuidAndExoMediaDrmProvider(
                                C.CLEARKEY_UUID,
                                androidx.media3.exoplayer.drm.FrameworkMediaDrm.DEFAULT_PROVIDER
                            )
                            .build(callback)
                    }
                } else null

            val buildPlayableSource: (MediaItem, androidx.media3.datasource.DataSource.Factory, Boolean) -> androidx.media3.exoplayer.source.MediaSource =
                { item, factory, useHls ->
                    when {
                        isRtspStream -> androidx.media3.exoplayer.rtsp.RtspMediaSource.Factory().createMediaSource(item)
                        isDashStream -> androidx.media3.exoplayer.dash.DashMediaSource.Factory(factory)
                            .apply { clearKeyDrmProvider?.let { setDrmSessionManagerProvider(it) } }
                            .createMediaSource(item)
                        useHls -> androidx.media3.exoplayer.hls.HlsMediaSource.Factory(factory)
                            .setAllowChunklessPreparation(!isLocalFile)
                            .apply { clearKeyDrmProvider?.let { setDrmSessionManagerProvider(it) } }
                            .createMediaSource(item)
                        else -> {
                            val videoFactory = if (
                                isDirectStream && !isLocalFile &&
                                (isChunkedAdaptiveVideo || streamUrl.contains("googlevideo.com", ignoreCase = true))
                            ) {
                                com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory(factory)
                            } else {
                                factory
                            }
                            val videoSource = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(videoFactory, extractorsFactory)
                                .apply { clearKeyDrmProvider?.let { setDrmSessionManagerProvider(it) } }
                                .createMediaSource(item)
                            val activeAudioUrl = externalAudioUrl?.takeIf { it.isNotBlank() && isDirectStream && !isLocalFile }
                            if (activeAudioUrl != null) {
                                val audioBaseFactory = if (!externalAudioUserAgent.isNullOrBlank()) {
                                    ZenkaiPlayerEngine.createDataSourceFactory(
                                        context = context,
                                        headers = emptyMap(),
                                        userAgent = externalAudioUserAgent,
                                        useCache = false
                                    )
                                } else {
                                    factory
                                }
                                val audioFactory = if (externalAudioTrackOnly && !activeAudioUrl.contains("googlevideo.com", ignoreCase = true)) {
                                    audioBaseFactory
                                } else {
                                    com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory(
                                        audioBaseFactory,
                                        com.nyyrox.aniverse.data.extractor.YouTubeChunkedDataSourceFactory.AUDIO_CHUNK_SIZE_BYTES
                                    )
                                }
                                val audioItem = MediaItem.Builder().setUri(Uri.parse(activeAudioUrl)).build()
                                val rawAudioSource = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(audioFactory)
                                    .createMediaSource(audioItem)
                                val audioSource: androidx.media3.exoplayer.source.MediaSource = if (externalAudioTrackOnly) {
                                    androidx.media3.exoplayer.source.FilteringMediaSource(rawAudioSource, C.TRACK_TYPE_AUDIO)
                                } else {
                                    rawAudioSource
                                }
                                androidx.media3.exoplayer.source.MergingMediaSource(false, false, videoSource, audioSource)
                            } else {
                                videoSource
                            }
                        }
                    }
                }

            if (adopted == null) {
                val autoAllowedInit = shouldAutoSwitchQuality(
                    hasExternalQualities = latestExternalQualities.isNotEmpty(),
                    isExternalAutoSelected = latestIsAutoQuality,
                    manualHlsHeight = userSelectedHlsInStream
                )
                val initMaxH = when {
                    tempStepDownMaxHeight > 0 && autoAllowedInit -> tempStepDownMaxHeight
                    latestExternalQualities.isEmpty() && preferredQualityHeight > 0 -> preferredQualityHeight
                    else -> Int.MAX_VALUE
                }
                val trackParamsBuilder = player.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .setMaxVideoSize(Int.MAX_VALUE, initMaxH)
                    .setMaxVideoBitrate(Int.MAX_VALUE)
                    .setPreferredAudioMimeTypes(
                        MimeTypes.AUDIO_E_AC3_JOC,
                        MimeTypes.AUDIO_E_AC3,
                        MimeTypes.AUDIO_TRUEHD,
                        MimeTypes.AUDIO_DTS_HD,
                        MimeTypes.AUDIO_DTS,
                        MimeTypes.AUDIO_AC3,
                        MimeTypes.AUDIO_OPUS,
                        MimeTypes.AUDIO_AAC
                    )
                if (!isTrailerMode) {
                    val initialAudioLang = when {
                        !isPartyGuest && preferredAudioLanguage.isNotBlank() -> preferredAudioLanguage
                        isMovie || isSeries || isDub -> "en"
                        else -> "ja"
                    }
                    trackParamsBuilder.setPreferredAudioLanguage(initialAudioLang)
                }
                player.trackSelectionParameters = trackParamsBuilder.build()

                player.setMediaSource(buildPlayableSource(mediaItem, dataSourceFactory, isHlsStream))
                player.setPlaybackSpeed(1.0f)
            }

            val playerListener = object : Player.Listener {
                override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                    val d = player.duration
                    if (d != C.TIME_UNSET && d > 0L) {
                        durationMs = d
                    }
                    isExoLive = player.isCurrentMediaItemLive
                    isExoSeekable = player.isCurrentMediaItemSeekable
                }

                override fun onPlaybackStateChanged(state: Int) {
                    isBuffering = state == Player.STATE_BUFFERING
                    isPlaying = PlayerPlaybackPlugin.isPlayingOrIntended(player)
                    isExoLive = player.isCurrentMediaItemLive
                    isExoSeekable = player.isCurrentMediaItemSeekable
                    val d = player.duration
                    if (d != C.TIME_UNSET && d > 0L) {
                        durationMs = d
                    }
                    if (state == Player.STATE_READY) {
                        val currentSeekable = player.isCurrentMediaItemSeekable
                        isExoSeekable = currentSeekable
                        if (!isEffectiveLive && !currentSeekable && !isTrailerMode &&
                            streamUrl.isNotBlank() && streamUrl !in unseekableAutoSwitchedUrls &&
                            latestOnAutoSwitchQualityTrack != null && latestExternalQualities.size > 1
                        ) {
                            val currentRes = latestExternalQualities.firstOrNull { it.streamUrl == streamUrl }?.resolutionNum
                            val candidate = latestExternalQualities
                                .asSequence()
                                .filter { q ->
                                    !q.isDownloadOnly &&
                                        !q.streamUrl.isNullOrBlank() &&
                                        q.streamUrl != streamUrl &&
                                        q.streamUrl !in unseekableAutoSwitchedUrls
                                }
                                .sortedWith(
                                    compareBy<CinePlayerQualityOption>(
                                        {
                                            val low = it.label.lowercase(Locale.US)
                                            if (low.contains("[download]") || low.contains("download server") || low.contains("direct download")) 1 else 0
                                        },
                                        { if (currentRes != null && it.resolutionNum == currentRes) 0 else 1 },
                                        { -(it.resolutionNum ?: 0) }
                                    )
                                )
                                .firstOrNull()
                            if (candidate != null) {
                                unseekableAutoSwitchedUrls = unseekableAutoSwitchedUrls + streamUrl
                                resumeToastText = "Mirror unseekable — switching to ${candidate.id}"
                                scope.launch {
                                    delay(2400)
                                    resumeToastText = null
                                }
                                latestOnAutoSwitchQualityTrack?.invoke(candidate)
                                return
                            }
                        }
                        hasStartedPlayback = true
                        isBuffering = false
                        if (liveReadySinceMs == 0L) liveReadySinceMs = System.currentTimeMillis()
                        durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: durationMs
                        val targetResume = streamChangeResumeMs ?: if (!hasAppliedInitialSeek) initialTimeMs else null
                        if (targetResume != null && targetResume > 1000L && !isEffectiveLive) {
                            val isNearEnd = durationMs > 0L && (targetResume >= durationMs - 25_000L || targetResume >= (durationMs * 0.90f).toLong())
                            if (!isNearEnd) {
                                PlayerPlaybackPlugin.seekTo(player, targetResume)
                                val sec = (targetResume / 1000) % 60
                                val min = (targetResume / (1000 * 60)) % 60
                                val hr = targetResume / (1000 * 60 * 60)
                                val timeStr = if (hr > 0) String.format(Locale.US, "%d:%02d:%02d", hr, min, sec) else String.format(Locale.US, "%d:%02d", min, sec)
                                resumeToastText = "Resumed from $timeStr"
                                scope.launch {
                                    delay(2800)
                                    resumeToastText = null
                                }
                            }
                            streamChangeResumeMs = null
                            hasAppliedInitialSeek = true
                        }
                    } else if (state == Player.STATE_ENDED) {
                        if (isEffectiveLive && exoPlayer === player) {
                            val playedLongEnough = liveReadySinceMs > 0L && (System.currentTimeMillis() - liveReadySinceMs > 15_000L)
                            if (playedLongEnough) {
                                liveSameUrlRetries = 0
                                liveReadySinceMs = 0L
                            }
                            if (liveSameUrlRetries < 2) {
                                liveSameUrlRetries++
                                isBuffering = true
                                player.seekToDefaultPosition()
                                player.prepare()
                                player.playWhenReady = true
                            } else if (props.onRefreshLiveStream != null) {
                                props.onRefreshLiveStream.invoke()
                            } else {
                                isPlaying = false
                            }
                        } else {
                            isPlaying = false
                            // Auto Play Next Episode (unless sleep timer set to stop after episode)
                            val validEnded = (player.duration > 10_000L && player.currentPosition > 5_000L) || (durationMs > 10_000L && currentPositionMs > 5_000L)
                            if (sleepTimerNow == -1 && validEnded) {
                                sleepTimerMinutes = 0
                                android.widget.Toast.makeText(context, "Sleep timer paused at end of episode", android.widget.Toast.LENGTH_SHORT).show()
                            } else if (exoPlayer === player && hasNextNow && autoPlayNow && !isNextTriggered && validEnded) {
                                isNextTriggered = true
                                onNextNow()
                            }
                        }
                    }
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    isPlaying = PlayerPlaybackPlugin.isPlayingOrIntended(player)
                }

                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = PlayerPlaybackPlugin.isPlayingOrIntended(player)
                    if (!playing && !isTrailerMode) {
                        com.nyyrox.aniverse.data.discord.DiscordRpcService.pausePresence()
                    }
                }

                override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                    refreshStreamInfo(player)
                    if (!isTrailerMode && videoSize.width > 0 && videoSize.height > 0) {
                        (context as? ComponentActivity)?.let { act ->
                            MainActivity.updatePipParams(
                                act,
                                PlayerPlaybackPlugin.isPlayingOrIntended(player),
                                android.util.Rational(videoSize.width, videoSize.height)
                            )
                        }
                    }
                }

                override fun onCues(cueGroup: CueGroup) {
                    if (activeLoadedCues.isEmpty() && isCaptionsEnabled) {
                        val rawCues = cueGroup.cues.mapNotNull { it.text?.toString() }
                            .joinToString("\n")
                            .trim()
                        activeCuesText = if (rawCues.isNotBlank()) rawCues else null
                    }
                }

                override fun onTracksChanged(tracks: Tracks) {
                    val audios = mutableListOf<AudioTrackInfo>()
                    val qualities = mutableListOf<QualityTrackInfo>()
                    val embeddedSubs = mutableListOf<SubtitleTrackInfo>()

                    for (gIdx in 0 until tracks.groups.size) {
                        val group = tracks.groups[gIdx]
                        val trackType = group.type

                        if (trackType == C.TRACK_TYPE_AUDIO) {
                            for (tIdx in 0 until group.length) {
                                val format = group.getTrackFormat(tIdx)
                                val lang = format.language ?: "und"
                                val baseLabel = formatAudioTrackLabel(format, audios.size)
                                val label = if (audios.any { it.label.equals(baseLabel, ignoreCase = true) }) {
                                    "$baseLabel #${audios.size + 1}"
                                } else {
                                    baseLabel
                                }
                                val supported = group.isTrackSupported(tIdx)
                                audios.add(
                                    AudioTrackInfo(
                                        groupIndex = gIdx,
                                        trackIndex = tIdx,
                                        label = if (!supported) "$label (Unsupported)" else label,
                                        language = lang,
                                        isSelected = group.isTrackSelected(tIdx),
                                        channelCount = format.channelCount.coerceAtLeast(1),
                                        sampleMimeType = format.sampleMimeType,
                                        isSupported = supported
                                    )
                                )
                            }
                        } else if (trackType == C.TRACK_TYPE_VIDEO) {
                            for (tIdx in 0 until group.length) {
                                val format = group.getTrackFormat(tIdx)
                                val normH = com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor
                                    .normalizeDimensionsToHeight(format.width, format.height)
                                val label = if (normH > 0) "${normH}p" else "Stream ${qualities.size + 1}"
                                qualities.add(
                                    QualityTrackInfo(
                                        groupIndex = gIdx,
                                        trackIndex = tIdx,
                                        height = normH,
                                        bitrate = format.bitrate,
                                        label = label,
                                        isSelected = group.isTrackSelected(tIdx)
                                    )
                                )
                            }
                        } else if (trackType == C.TRACK_TYPE_TEXT && (!isHlsStream || isMovie || isSeries || isLocalFile)) {
                            for (tIdx in 0 until group.length) {
                                val format = group.getTrackFormat(tIdx)
                                val idStr = format.id.orEmpty()
                                // Skip ExoPlayer side-loaded external subtitle configs we attached via MediaItem
                                val rawLabel = format.label?.trim().orEmpty()
                                val langCode = format.language ?: "und"
                                val dispLang = try {
                                    if (langCode != "und" && langCode.isNotBlank()) {
                                        Locale(langCode).getDisplayLanguage(Locale.ENGLISH).replaceFirstChar { it.uppercase() }
                                    } else ""
                                } catch (_: Exception) { "" }
                                val label = when {
                                    rawLabel.isNotBlank() && dispLang.isNotBlank() && !rawLabel.contains(dispLang, ignoreCase = true) -> "$dispLang ($rawLabel)"
                                    rawLabel.isNotBlank() -> rawLabel
                                    dispLang.isNotBlank() -> dispLang
                                    else -> "Embedded Track ${embeddedSubs.size + 1}"
                                }
                                // Skip if it matches an already attached external subtitle label+url
                                if (!idStr.startsWith("http", ignoreCase = true)) {
                                    embeddedSubs.add(
                                        SubtitleTrackInfo(
                                            groupIndex = gIdx,
                                            trackIndex = tIdx,
                                            label = label,
                                            language = dispLang.ifBlank { langCode },
                                            isSelected = group.isTrackSelected(tIdx)
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Never strip real container tracks from MKV/MP4/Movies/Series; only apply strict single-track filter on explicit SUB/DUB HLS-only anime downloads.
                    val isContainerMedia = playUrl.contains(".mkv", ignoreCase = true) ||
                        stream.streamUrl.contains(".mkv", ignoreCase = true) ||
                        playUrl.contains(".mp4", ignoreCase = true) ||
                        stream.streamUrl.contains(".mp4", ignoreCase = true) ||
                        playUrl.contains(".webm", ignoreCase = true)
                    val isSingleAudioDownload = isLocalFile &&
                        !isMovie &&
                        !isSeries &&
                        !isContainerMedia &&
                        isHlsStream &&
                        (props.audioMode.equals("SUB", ignoreCase = true) || props.audioMode.equals("DUB", ignoreCase = true)) &&
                        props.audioMode?.contains("MULTI", ignoreCase = true) != true
                    val filteredAudios = if (isSingleAudioDownload && audios.size > 1) {
                        if (isDub || props.audioMode?.contains("DUB", ignoreCase = true) == true) {
                            audios.filter {
                                it.language.startsWith("en", ignoreCase = true) ||
                                it.label.contains("english", ignoreCase = true) ||
                                it.label.contains("dub", ignoreCase = true)
                            }.ifEmpty { audios.takeLast(1) }
                        } else {
                            audios.filter {
                                it.language.startsWith("ja", ignoreCase = true) ||
                                it.label.contains("japanese", ignoreCase = true) ||
                                it.label.contains("native", ignoreCase = true) ||
                                it.label.contains("sub", ignoreCase = true)
                            }.ifEmpty { audios.take(1) }
                        }
                    } else {
                        audios
                    }

                    audioTracks = filteredAudios
                    qualityTracks = qualities.sortedByDescending { it.height }
                    subtitleTracks = embeddedSubs
                    refreshStreamInfo(player)
                    onActiveAudioTracksState?.invoke(
                        filteredAudios.firstOrNull { it.isSelected },
                        filteredAudios.size > 1
                    )

                    val partyTargetNow = props.watchPartyController?.targetAudioTrack?.value
                    val shouldFollowPartyTrack = props.watchPartyController != null &&
                        partyTargetNow != null &&
                        (!props.watchPartyController.isHost || !props.watchPartyController.hostOnly.value)

                    if (shouldFollowPartyTrack && partyTargetNow != null && filteredAudios.isNotEmpty()) {
                        val hostMatch = matchPartyAudioTrack(filteredAudios, partyTargetNow)
                        if (hostMatch != null) {
                            if (!hostMatch.isSelected) {
                                applyExoAudioTrack(player, hostMatch)
                            }
                            onActiveAudioTracksState?.invoke(hostMatch, filteredAudios.size > 1)
                        }
                    } else if (!hasUserSelectedAudioInSession && audios.isNotEmpty()) {
                        fun pickRankedAudio(predicate: (AudioTrackInfo) -> Boolean): AudioTrackInfo? =
                            audios.filter(predicate).maxByOrNull {
                                scoreAudioTrackFormatRank(it.sampleMimeType, it.channelCount, it.isSupported)
                            }
                        val targetAudio = if (!isPartyGuest && preferredAudioLanguage.isNotBlank()) {
                            pickRankedAudio {
                                it.language.equals(preferredAudioLanguage, ignoreCase = true) ||
                                it.label.equals(preferredAudioLanguage, ignoreCase = true) ||
                                it.label.contains(preferredAudioLanguage, ignoreCase = true)
                            }
                        } else if (isMovie || isSeries) {
                            pickRankedAudio {
                                it.language.startsWith("en", ignoreCase = true) ||
                                it.label.contains("english", ignoreCase = true)
                            } ?: pickRankedAudio { true }
                        } else if (isDub || props.audioMode?.contains("DUB", ignoreCase = true) == true) {
                            // In DUB mode: default to English track if user hasn't explicitly selected
                            pickRankedAudio {
                                it.language.startsWith("en", ignoreCase = true) ||
                                it.label.contains("english", ignoreCase = true) ||
                                it.label.contains("dub", ignoreCase = true)
                            } ?: pickRankedAudio { true }
                        } else {
                            // In SUB mode: default to Japanese/Native track
                            pickRankedAudio {
                                it.language.startsWith("ja", ignoreCase = true) ||
                                it.label.contains("japanese", ignoreCase = true) ||
                                it.label.contains("native", ignoreCase = true)
                            } ?: pickRankedAudio { true }
                        }

                        if (targetAudio != null && !targetAudio.isSelected) {
                            applyExoAudioTrack(player, targetAudio)
                        }
                    }

                    // Auto-apply saved video quality preference only when Auto is active or manual HLS tier was selected
                    val autoAllowed = shouldAutoSwitchQuality(
                        hasExternalQualities = latestExternalQualities.isNotEmpty(),
                        isExternalAutoSelected = latestIsAutoQuality,
                        manualHlsHeight = userSelectedHlsInStream
                    )
                    val effectivePrefH = tempStepDownMaxHeight.takeIf { it > 0 && autoAllowed }
                        ?: userSelectedHlsInStream.takeIf { it > 0 }
                        ?: preferredQualityHeight.takeIf { it > 0 && latestExternalQualities.isEmpty() }
                        ?: 0
                    val hasManualOverride = player.trackSelectionParameters.overrides.values.any { it.type == C.TRACK_TYPE_VIDEO }
                    if (!hasManualOverride && effectivePrefH > 0 && qualities.isNotEmpty()) {
                        val matchingQuality = qualities.firstOrNull { it.height == effectivePrefH }
                            ?: qualities.filter { it.height in 1..effectivePrefH }.maxByOrNull { it.height }
                        if (matchingQuality != null && !matchingQuality.isSelected) {
                            try {
                                val grp = tracks.groups[matchingQuality.groupIndex]
                                player.trackSelectionParameters = player.trackSelectionParameters
                                    .buildUpon()
                                    .setOverrideForType(
                                        TrackSelectionOverride(grp.mediaTrackGroup, matchingQuality.trackIndex)
                                    )
                                    .build()
                            } catch (_: Exception) {}
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    val codeName = error.errorCodeName
                    val code = error.errorCode
                    val cause = error.cause
                    val issueMsg = when {
                        cause is HttpDataSource.InvalidResponseCodeException ->
                            "HTTP ${cause.responseCode}: ${cause.message ?: "Forbidden / Access Denied by Server"}"
                        cause is HttpDataSource.HttpDataSourceException ->
                            cause.message ?: "HTTP Data Source Network Issue"
                        cause != null && !cause.message.isNullOrBlank() -> cause.message!!
                        !error.message.isNullOrBlank() -> error.message!!
                        else -> "Playback failed: stream unreachable or format unsupported."
                    }
                    playbackErrorCode = "$codeName ($code)"
                    playbackErrorInfo = issueMsg
                    android.util.Log.e("CinePlayerView", "Player error: $codeName ($code): $issueMsg", error)

                    // Live sliding DVR window advanced past buffered segment -> re-sync to default live edge immediately
                    if (code == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                        val playedLongEnough = liveReadySinceMs > 0L && (System.currentTimeMillis() - liveReadySinceMs > 15_000L)
                        if (playedLongEnough) {
                            liveSameUrlRetries = 0
                            liveReadySinceMs = 0L
                        }
                        if (liveSameUrlRetries < 3) {
                            liveSameUrlRetries++
                            playbackErrorCode = null
                            playbackErrorInfo = null
                            isBuffering = true
                            player.seekToDefaultPosition()
                            player.prepare()
                            player.playWhenReady = true
                            return
                        }
                    }

                    // If stream fails with network, timeout, bad HTTP status, or HTML masquerading as media, try alternate transport at most once (Proxy <-> Direct)
                    val retryableTransportError = code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                        code == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                        code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                        code == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                        code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                        code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
                    if (!isLocalFile && !isAlreadyProxy && !isDashStream && !isRtspStream && !hasDrm && retryableTransportError) {
                        val currentPlayUri = player.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
                        val currentlyProxied = currentPlayUri.startsWith("http://127.0.0.1") || currentPlayUri.startsWith("http://localhost")
                        if (currentlyProxied) {
                            triedProxyTransport = true
                            if (!triedDirectTransport && playUrl.startsWith("http", ignoreCase = true)) {
                                triedDirectTransport = true
                                val rawUrl = stream.streamUrl
                                android.util.Log.w("CinePlayerView", "Proxy failed ($code), trying direct remote CDN stream once: $rawUrl")
                                val directItem = mediaItem.buildUpon().setUri(Uri.parse(rawUrl)).build()
                                val directSource = buildPlayableSource(directItem, dataSourceFactory, isHlsStream)
                                playbackErrorCode = null
                                playbackErrorInfo = null
                                isBuffering = true
                                player.setMediaSource(directSource)
                                player.prepare()
                                player.playWhenReady = true
                                return
                            }
                        } else if (!isTrailerMode) {
                            triedDirectTransport = true
                            if (!triedProxyTransport) {
                                triedProxyTransport = true
                                val retryAsHls = isHlsStream ||
                                    ((code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                                        code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED) &&
                                        !playUrl.contains(".mp4", ignoreCase = true) &&
                                        !playUrl.contains(".mkv", ignoreCase = true))
                                val fallbackTargetUrl = if (playUrl.contains("webpage-launchpad.lovable.app/api/public/proxy", ignoreCase = true)) {
                                    runCatching {
                                        android.net.Uri.parse(playUrl).getQueryParameter("url")
                                            ?.takeIf { it.startsWith("http", ignoreCase = true) }
                                    }.getOrNull() ?: playUrl
                                } else {
                                    playUrl
                                }
                                val proxyHdrs = buildMap {
                                    putAll(effectiveHeaders)
                                    if (fallbackTargetUrl != playUrl && fallbackTargetUrl.contains("flixcloud", ignoreCase = true)) {
                                        put("Referer", "https://flixcloud.cc/")
                                        put("Origin", "https://flixcloud.cc")
                                    }
                                    if (retryAsHls) put("X-Is-Hls", "1")
                                    put("X-Cs3-Stream", "1")
                                }
                                val proxyUrl = StreamProxyServer.buildProxyUrl(fallbackTargetUrl, proxyHdrs)
                                android.util.Log.w("CinePlayerView", "Direct stream failed ($code), trying fallback via StreamProxyServer once (hls=$retryAsHls): $proxyUrl")
                                val fallbackItem = mediaItem.buildUpon()
                                    .setUri(Uri.parse(proxyUrl))
                                    .apply {
                                        if (retryAsHls) setMimeType(MimeTypes.APPLICATION_M3U8)
                                    }
                                    .build()
                                val fallbackSource = buildPlayableSource(
                                    fallbackItem,
                                    ZenkaiPlayerEngine.createDataSourceFactory(context, emptyMap(), StreamSniffer.TARGET_UA, useCache = false),
                                    retryAsHls
                                )
                                playbackErrorCode = null
                                playbackErrorInfo = null
                                isBuffering = true
                                player.setMediaSource(fallbackSource)
                                player.prepare()
                                player.playWhenReady = true
                                return
                            }
                        }
                    }

                    // Live stream transient dropout recovery (seek to live edge & re-prepare once before escalating to URL refresh/fallback)
                    if (isEffectiveLive &&
                        code != PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
                        retryableTransportError &&
                        liveSameUrlRetries < 1
                    ) {
                        liveSameUrlRetries++
                        liveReadySinceMs = 0L
                        playbackErrorCode = null
                        playbackErrorInfo = null
                        isBuffering = true
                        player.seekToDefaultPosition()
                        player.prepare()
                        player.playWhenReady = true
                        return
                    }

                    // If ExoPlayer fails on a sniffed stream (e.g. HTTP 403 / 2004 or CDN CORS token expired), fallback to Iframe player
                    if (engineMode == PlayerEngineMode.NATIVE_EXO && sniffedStream != null && streamUrl != sniffedStream?.streamUrl) {
                        android.util.Log.w("CinePlayerView", "Falling back to IFRAME_FALLBACK due to stream error: $issueMsg")
                        engineMode = PlayerEngineMode.IFRAME_FALLBACK
                        return
                    }

                    onPlaybackFailed()
                }
            }
            player.addListener(playerListener)
            listenerRefs.add(playerListener)

            if (adopted == null) {
                player.prepare()
                player.playWhenReady = !startPaused && !ZenkaiCastManager.state.value.isConnected
            }
            exoPlayer = player
            if (adopted != null) {
                // replay state the new listener missed while the player lived in the mini player
                playerListener.onTracksChanged(player.currentTracks)
                playerListener.onPlaybackStateChanged(player.playbackState)
                playerListener.onIsPlayingChanged(player.isPlaying)
                val vs = player.videoSize
                if (vs.width > 0 && vs.height > 0) playerListener.onVideoSizeChanged(vs)
                // paused adopt: force a frame onto the new surface
                if (!player.playWhenReady) PlayerPlaybackPlugin.seekTo(player, player.currentPosition)
            }
            if (!isTrailerMode) {
                val effHasNext = !isMovie && hasNextEpisode
                val effHasPrev = !isMovie && hasPreviousEpisode
                com.nyyrox.aniverse.service.ActivePlayerHolder.attach(
                    exoPlayer = player,
                    skipNext = if (effHasNext) onNextEpisode else null,
                    skipPrev = if (effHasPrev) onPreviousEpisode else null,
                    hasNextEp = effHasNext,
                    hasPrevEp = effHasPrev
                )
                val attachIntent = Intent(context, com.nyyrox.aniverse.service.PlayerNotificationService::class.java).apply {
                    action = com.nyyrox.aniverse.service.PlayerNotificationService.ACTION_ATTACH
                }
                try {
                    context.startService(attachIntent)
                } catch (_: IllegalStateException) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        try { context.startForegroundService(attachIntent) } catch (_: Exception) {}
                    }
                } catch (_: Exception) {}
            }
        }
    }

    LaunchedEffect(exoPlayer, hasNextEpisode, hasPreviousEpisode, isTrailerMode, isMovie) {
        if (isTrailerMode) return@LaunchedEffect
        val effHasNext = !isMovie && hasNextEpisode
        val effHasPrev = !isMovie && hasPreviousEpisode
        exoPlayer?.let {
            com.nyyrox.aniverse.service.ActivePlayerHolder.updateNavigation(
                hasNextEp = effHasNext,
                hasPrevEp = effHasPrev,
                skipNext = if (effHasNext) onNextEpisode else null,
                skipPrev = if (effHasPrev) onPreviousEpisode else null
            )
            val updateIntent = Intent(context, com.nyyrox.aniverse.service.PlayerNotificationService::class.java).apply {
                action = com.nyyrox.aniverse.service.PlayerNotificationService.ACTION_UPDATE
            }
            try { context.startService(updateIntent) } catch (_: Exception) {}
        }
    }

    // Periodic time tick & progress reporting & subtitle cue sync & auto-skip intro/outro
    LaunchedEffect(exoPlayer, engineMode, initialTimeMs, activeLoadedCues, isCaptionsEnabled, subSyncMs, autoSkipIntroOutroEnabled, skipIntervals) {
        var lastProgressReport = 0L
        var lastAutoSkippedKey: String? = null
        var lastUiTimeSyncMs = 0L
        while (engineMode == PlayerEngineMode.NATIVE_EXO) {
            exoPlayer?.let { p ->
                val livePos = p.currentPosition.coerceAtLeast(0L)
                val now = System.currentTimeMillis()

                if (!hasAppliedInitialSeek && p.playbackState == Player.STATE_READY) {
                    hasAppliedInitialSeek = true
                    val dur = p.duration.coerceAtLeast(0L)
                    val isNearEnd = dur > 0L && (initialTimeMs >= dur - 25_000L || initialTimeMs >= (dur * 0.90f).toLong())
                    if (initialTimeMs > 2000L && !isNearEnd) {
                        PlayerPlaybackPlugin.seekTo(p, initialTimeMs)
                    }
                }

                // Update UI progress/seekbar throttled to 100ms for silky UI performance
                val pbState = p.playbackState
                if (pbState == Player.STATE_READY && isBuffering) {
                    isBuffering = false
                    hasStartedPlayback = true
                } else if (pbState == Player.STATE_BUFFERING && !isBuffering) {
                    isBuffering = true
                }
                if (p.isPlaying && !hasStartedPlayback) {
                    hasStartedPlayback = true
                }
                val liveDur = p.duration
                isExoLive = p.isCurrentMediaItemLive
                isExoSeekable = p.isCurrentMediaItemSeekable
                liveBehindMs = p.currentLiveOffset.takeIf { it != C.TIME_UNSET && it >= 0L } ?: 0L
                if (liveDur != C.TIME_UNSET && liveDur > 0L && liveDur != durationMs) {
                    durationMs = liveDur
                }
                val uiIntervalMs = if (showControls || isScrubbing || isSwipeSeeking) 120L else 1000L
                if (now - lastUiTimeSyncMs >= uiIntervalMs || kotlin.math.abs(livePos - currentPositionMs) > 1200L) {
                    currentPositionMs = livePos
                    bufferedPositionMs = p.bufferedPosition.coerceAtLeast(0L)
                    lastUiTimeSyncMs = now
                    if (liveDur != C.TIME_UNSET && liveDur > 0L) {
                        durationMs = liveDur
                        if (!isEffectiveLive && livePos > 0L && (initialTimeMs <= 1000L || hasAppliedInitialSeek || livePos >= initialTimeMs - 5_000L) && (now - lastProgressReport >= 1000L)) {
                            onProgressUpdate(livePos, durationMs)
                            if (showPlayerSettingsModal || (now / 1000L) % 15L == 0L) {
                                refreshStreamInfo(p)
                            }
                            lastProgressReport = now
                        }
                    } else if (isEffectiveLive && (now - lastProgressReport >= 1000L)) {
                        if (showPlayerSettingsModal || (now / 1000L) % 15L == 0L) {
                            refreshStreamInfo(p)
                        }
                        lastProgressReport = now
                    }
                }

                // Fallback: reached/passed declared duration without STATE_ENDED
                val durEnd = p.duration
                if (durEnd > 10_000L && livePos >= durEnd - 300L && livePos > 15_000L && hasNextNow && autoPlayNow && !isNextTriggered && !isScrubbing && !isSwipeSeeking) {
                    isNextTriggered = true
                    onNextNow()
                }

                // Auto-skip Intro / Outro when enabled
                if (autoSkipIntroOutroEnabled && skipIntervals.isNotEmpty() && !isScrubbing && !isSwipeSeeking && p.isCurrentMediaItemSeekable) {
                    val matchingInterval = skipIntervals.firstOrNull { livePos in it.startTimeMs until it.endTimeMs }
                    if (matchingInterval != null) {
                        val key = "${matchingInterval.startTimeMs}_${matchingInterval.endTimeMs}"
                        if (lastAutoSkippedKey != key) {
                            lastAutoSkippedKey = key
                            val normType = matchingInterval.skipType.lowercase(Locale.US)
                            val isOutroType = normType == "ed" || normType == "mixed-ed" || normType == "outro" || normType == "credits"
                            val dur = p.duration
                            if (isOutroType && dur > 0L && matchingInterval.endTimeMs >= dur - 1500L && hasNextNow && !isNextTriggered) {
                                isNextTriggered = true
                                onNextNow()
                            } else {
                                val target = if (dur > 0L) {
                                    minOf(matchingInterval.endTimeMs + 200L, (dur - 400L).coerceAtLeast(matchingInterval.startTimeMs))
                                } else {
                                    matchingInterval.endTimeMs + 200L
                                }
                                PlayerPlaybackPlugin.seekTo(p, target)
                            }
                            val skipLabel = when (normType) {
                                "op", "mixed-op", "intro" -> "Intro"
                                "ed", "mixed-ed", "outro", "credits" -> "Outro"
                                "preview" -> "Preview"
                                else -> "Recap"
                            }
                            resumeToastText = "Skipped $skipLabel"
                            scope.launch {
                                delay(2200)
                                if (resumeToastText == "Skipped $skipLabel") {
                                    resumeToastText = null
                                }
                            }
                        }
                    }
                }

                // Subtitle sync with parsed cues (strictly matching seekbar / playback timestamp)
                if (isCaptionsEnabled && activeLoadedCues.isNotEmpty()) {
                    val effectivePos = when {
                        isScrubbing -> scrubPositionMs
                        isSwipeSeeking -> swipeSeekTargetMs
                        else -> livePos
                    }
                    val pos = effectivePos - subSyncMs
                    val activeCues = findActiveCuesAt(activeLoadedCues, pos)
                    val newCueText = if (activeCues.isNotEmpty()) {
                        activeCues.map { it.text }.distinct().joinToString("\n")
                    } else null
                    if (activeCuesText != newCueText) {
                        activeCuesText = newCueText
                    }

                    // Lookahead Translation: pre-translate 4-5 cues ahead in the background!
                    val currentCueIdx = findCueIndexAt(activeLoadedCues, pos)
                    val targetLang = translationTargetLangCode
                    if (targetLang != null && currentCueIdx >= 0 && currentCueIdx != lastPrefetchedCueIndex) {
                        lastPrefetchedCueIndex = currentCueIdx
                        scope.launch(Dispatchers.IO) {
                            TranslationService.prefetchUpcomingCues(
                                cues = activeLoadedCues,
                                currentIndex = currentCueIdx,
                                lookaheadCount = 5,
                                targetLangCode = targetLang
                            )
                        }
                    }
                } else if (!isCaptionsEnabled) {
                    if (activeCuesText != null) {
                        activeCuesText = null
                    }
                }
            }

            // Adaptive power-saving tick: 50ms when scrubbing, 120ms for live captions/visible controls,
            // 350ms when playing with controls hidden, 500ms when paused.
            val tickMs = when {
                isScrubbing || isSwipeSeeking -> 50L
                exoPlayer?.isPlaying == true && (showControls || (isCaptionsEnabled && activeLoadedCues.isNotEmpty())) -> 120L
                exoPlayer?.isPlaying == true -> 350L
                else -> 500L
            }
            delay(tickMs)
        }
    }

    val performPark = remember(anilistId, episode, streamUrl, title, episodeTitle, engineMode) {
        {
            val p0 = exoPlayer
            val st = sniffedStream
            val req = MiniPlayerManager.freshRequest() ?: MiniPlayerManager.ParkRequest(anilistId, episode, null)
            if (p0 != null && st != null && engineMode == PlayerEngineMode.NATIVE_EXO &&
                (p0.playbackState == Player.STATE_READY || p0.playbackState == Player.STATE_BUFFERING) &&
                p0.playerError == null) {
                val pos = p0.currentPosition.coerceAtLeast(0L)
                val dur = p0.duration.coerceAtLeast(0L)
                if (pos > 0L && (initialTimeMs <= 1000L || hasAppliedInitialSeek || pos >= initialTimeMs - 5_000L)) onProgressUpdate(pos, dur)
                listenerRefs.forEach { p0.removeListener(it) }
                listenerRefs.clear()
                com.nyyrox.aniverse.service.ActivePlayerHolder.updateNavigation(false, false, null, null)
                try {
                    context.startService(Intent(context, com.nyyrox.aniverse.service.PlayerNotificationService::class.java).apply {
                        action = com.nyyrox.aniverse.service.PlayerNotificationService.ACTION_UPDATE
                    })
                } catch (_: Exception) {}
                com.nyyrox.aniverse.data.discord.DiscordRpcService.clearPresence()
                val parkSubtitle = when (req.movieType) {
                    "movie" -> "Movie"
                    "tv" -> "S${req.season} · Ep $episode" + (episodeTitle?.let { " · $it" } ?: "")
                    else -> "Episode $episode" + (episodeTitle?.let { " - $it" } ?: "")
                }
                MiniPlayerManager.park(
                    MiniPlayerManager.Parked(
                        player = p0,
                        routeAnimeId = req.routeAnimeId,
                        anilistId = anilistId,
                        episode = episode,
                        providerId = req.providerId,
                        streamUrl = streamUrl,
                        sniffed = st,
                        title = title,
                        subtitle = parkSubtitle,
                        onProgress = onProgressUpdate,
                        movieType = req.movieType,
                        season = req.season
                    ),
                    context
                )
                exoPlayer = null
            }
        }
    }

    LaunchedEffect(performPark, exoPlayer, sniffedStream, engineMode, isTrailerMode) {
        if (isTrailerMode) return@LaunchedEffect
        if (exoPlayer != null && sniffedStream != null && engineMode == PlayerEngineMode.NATIVE_EXO) {
            MiniPlayerManager.parkNow = performPark
        } else {
            MiniPlayerManager.parkNow = null
        }
    }

    // Clean up on dispose & save final timestamp (or hand the player to the mini player)
    DisposableEffect(streamUrl, isTrailerMode) {
        onDispose {
            val p0 = exoPlayer
            if (isTrailerMode) {
                exoPlayer = null
                if (p0 != null) {
                    try {
                        listenerRefs.forEach { p0.removeListener(it) }
                        listenerRefs.clear()
                        p0.stop()
                        p0.release()
                    } catch (_: Exception) {}
                }
                return@onDispose
            }
            MiniPlayerManager.parkNow = null
            if (p0 != null && MiniPlayerManager.parked?.player !== p0) {
                val req = MiniPlayerManager.freshRequest()
                val st = sniffedStream
                val canPark = req != null && req.episode == episode && st != null &&
                    engineMode == PlayerEngineMode.NATIVE_EXO &&
                    (p0.playbackState == Player.STATE_READY || p0.playbackState == Player.STATE_BUFFERING) &&
                    p0.playerError == null
                exoPlayer = null

                if (canPark && st != null && req != null) {
                    val pos = p0.currentPosition.coerceAtLeast(0L)
                    val dur = p0.duration.coerceAtLeast(0L)
                    if (pos > 0L && (initialTimeMs <= 1000L || hasAppliedInitialSeek || pos >= initialTimeMs - 5_000L)) onProgressUpdate(pos, dur)
                    listenerRefs.forEach { p0.removeListener(it) }
                    listenerRefs.clear()
                    com.nyyrox.aniverse.service.ActivePlayerHolder.updateNavigation(false, false, null, null)
                    try {
                        context.startService(Intent(context, com.nyyrox.aniverse.service.PlayerNotificationService::class.java).apply {
                            action = com.nyyrox.aniverse.service.PlayerNotificationService.ACTION_UPDATE
                        })
                    } catch (_: Exception) {}
                    com.nyyrox.aniverse.data.discord.DiscordRpcService.clearPresence()
                    val parkSubtitle = when (req.movieType) {
                        "movie" -> "Movie"
                        "tv" -> "S${req.season} · Ep $episode" + (episodeTitle?.let { " · $it" } ?: "")
                        else -> "Episode $episode" + (episodeTitle?.let { " - $it" } ?: "")
                    }
                    MiniPlayerManager.park(
                        MiniPlayerManager.Parked(
                            player = p0,
                            routeAnimeId = req.routeAnimeId,
                            anilistId = anilistId,
                            episode = episode,
                            providerId = req.providerId,
                            streamUrl = streamUrl,
                            sniffed = st,
                            title = title,
                            subtitle = parkSubtitle,
                            onProgress = onProgressUpdate,
                            movieType = req.movieType,
                            season = req.season
                        ),
                        context
                    )
                } else {
                    MiniPlayerManager.parkRequest = null
                    com.nyyrox.aniverse.service.ActivePlayerHolder.detach()
                    val stopIntent = Intent(context, com.nyyrox.aniverse.service.PlayerNotificationService::class.java).apply {
                        action = com.nyyrox.aniverse.service.PlayerNotificationService.ACTION_DETACH
                    }
                    try { context.startService(stopIntent) } catch (_: Exception) {}
                    com.nyyrox.aniverse.data.discord.DiscordRpcService.clearPresence()
                    val pos = p0.currentPosition.coerceAtLeast(0L)
                    val dur = p0.duration.coerceAtLeast(0L)
                    if (pos > 0L && (initialTimeMs <= 1000L || hasAppliedInitialSeek || pos >= initialTimeMs - 5_000L)) {
                        onProgressUpdate(pos, dur)
                    }
                    try {
                        p0.stop()
                        p0.release()
                    } catch (_: Exception) {}
                    com.nyyrox.aniverse.data.discord.DiscordRpcService.clearPresence()
                }
            }
        }
    }

    run {
    val hasAnyPlayerModal = showPlayerSettingsModal || showCaptionModal || showCaptionSettingsModal ||
        showCcAudioSheet || showAudioSheet || showCastSheet || isLiveChatOpen
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause, Key.Spacebar -> {
                        showControls = true
                        isAutoHideTransition = false
                        controlsTimeoutKey++
                        PlayerPlaybackPlugin.togglePlayPause(exoPlayer, context)
                        true
                    }
                    Key.MediaRewind -> {
                        showControls = true
                        controlsTimeoutKey++
                        PlayerPlaybackPlugin.seekBy(exoPlayer, -10_000L)
                        true
                    }
                    Key.MediaFastForward -> {
                        showControls = true
                        controlsTimeoutKey++
                        PlayerPlaybackPlugin.seekBy(exoPlayer, 10_000L)
                        true
                    }
                    Key.Menu, Key.Info -> {
                        showControls = !showControls
                        isAutoHideTransition = false
                        controlsTimeoutKey++
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (!showControls && !isScreenLocked && !hasAnyPlayerModal) {
                            showControls = true
                            isAutoHideTransition = false
                            controlsTimeoutKey++
                            true
                        } else false
                    }
                    Key.DirectionLeft -> {
                        if (!showControls && !isScreenLocked && !hasAnyPlayerModal && !isPartyGuest) {
                            PlayerPlaybackPlugin.seekBy(exoPlayer, -10_000L)
                            accumulatedSeekSeconds = if (doubleTapSide == "LEFT") accumulatedSeekSeconds + 10 else 10
                            doubleTapSide = "LEFT"
                            doubleTapTriggerKey++
                            controlsTimeoutKey++
                            true
                        } else false
                    }
                    Key.DirectionRight -> {
                        if (!showControls && !isScreenLocked && !hasAnyPlayerModal && !isPartyGuest) {
                            PlayerPlaybackPlugin.seekBy(exoPlayer, 10_000L)
                            accumulatedSeekSeconds = if (doubleTapSide == "RIGHT") accumulatedSeekSeconds + 10 else 10
                            doubleTapSide = "RIGHT"
                            doubleTapTriggerKey++
                            controlsTimeoutKey++
                            true
                        } else false
                    }
                    Key.DirectionUp -> {
                        if (!showControls && !hasAnyPlayerModal) {
                            showControls = true
                            isAutoHideTransition = false
                            controlsTimeoutKey++
                            true
                        } else false
                    }
                    else -> false
                }
            }
    ) {
        when (engineMode) {
            PlayerEngineMode.SNIFFING -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CxLoader(
                        accentColor = playerCustomization.accentColor.resolvedColor(),
                        subtitle = if (isDirectStream) "Loading..." else null
                    )
                }
            }

            PlayerEngineMode.NATIVE_EXO -> {
                val partyCtrl = props.watchPartyController
                val showLiveChatSplit = partyCtrl != null && isLiveChatOpen && isLiveChatAllowed && !isInPip && !isTrailerMode
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val targetSplitWidth = when {
                        !showLiveChatSplit -> 0.dp
                        maxWidth >= 700.dp -> (maxWidth * 0.32f).coerceIn(245.dp, 315.dp)
                        maxWidth >= 500.dp -> (maxWidth * 0.36f).coerceIn(220.dp, 275.dp)
                        else -> (maxWidth * 0.44f).coerceIn(200.dp, 245.dp)
                    }
                    val animatedSplitWidth by animateDpAsState(
                        targetValue = targetSplitWidth,
                        animationSpec = tween(220),
                        label = "liveChatSplitWidth"
                    )
                    // Left Video + Controls Pane (inside BoxScope — no RowScope leakage)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(end = animatedSplitWidth)
                    ) {
                var exoSurfaceCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
                var swipeUpZoomProgress by remember { mutableFloatStateOf(0f) }
                val animatedSwipeUpZoom by animateFloatAsState(
                    targetValue = swipeUpZoomProgress,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "swipeUpZoom"
                )
                LaunchedEffect(isFullscreen) {
                    swipeUpZoomProgress = 0f
                }
                // ExoPlayer Surface Container (splits cleanly beside YouTube-style Live Chat when open)
                Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (animatedSwipeUpZoom > 0.001f) {
                                    val s = 1f + animatedSwipeUpZoom * 0.10f
                                    scaleX = s
                                    scaleY = s
                                }
                            }
                            .onGloballyPositioned { exoSurfaceCoordinates = it }
                        .pointerInput(isScreenLocked, isInPip) {
                            var lastTapTime = 0L
                            var lastTapX = 0f
                            var singleTapJob: kotlinx.coroutines.Job? = null

                            awaitEachGesture {
                                if (isInPip) return@awaitEachGesture
                                try {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    if (isScreenLocked) {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) {
                                                try { change.consume() } catch (_: Exception) {}
                                                showUnlockPrompt = true
                                                unlockPromptTimerKey++
                                                break
                                            }
                                        }
                                        return@awaitEachGesture
                                    }

                                    val startX = down.position.x
                                    val startY = down.position.y
                                    val rootStartY = exoSurfaceCoordinates?.localToRoot(down.position)?.y ?: down.position.y
                                    val doubleTapZone = PlayerGesturePlugin.classifyDoubleTapZone(startX, size.width.toFloat())
                                    val isRightSide = doubleTapZone == PlayerDoubleTapZone.RIGHT
                                    val isLeftSide = doubleTapZone == PlayerDoubleTapZone.LEFT
                                    var hasDragged = false
                                    var dragMode = PlayerDragMode.NONE
                                    var lastDragYDown = 0f
                                    val touchSlopPx = maxOf(viewConfiguration.touchSlop, 10.dp.toPx())
                                    val doubleTapMaxDistancePx = 96.dp.toPx()
                                    val seekSpanWidthPx = kotlin.math.min(size.width.toFloat(), 640.dp.toPx()).coerceAtLeast(1f)
                                    val verticalGestureSpanPx = (size.height * 0.6f).coerceIn(140.dp.toPx(), 280.dp.toPx())
                                    val initialSeekPosMs = currentPositionMs

                                    val startVol = PlayerGesturePlugin.getVolumeFraction(context)
                                    val startBright = PlayerGesturePlugin.getBrightnessFraction(activity)
                                    var initialPinchSpan = -1f
                                    var pinchTriggered = false
                                    var twoFingerStartY = -1f

                                    val hold2xJob = scope.launch {
                                        if (!currentGestureSettings.masterEnabled || !currentGestureSettings.holdTo2xEnabled) return@launch
                                        delay(380L)
                                        if (!hasDragged && isPlaying) {
                                            isHolding2x = true
                                            try {
                                                exoPlayer?.playbackParameters = PlaybackParameters(2.0f)
                                            } catch (_: Exception) {}
                                        }
                                    }

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pressedPointers = event.changes.filter { it.pressed }
                                        if (pressedPointers.size >= 2) {
                                            hold2xJob.cancel()
                                            if (isHolding2x) {
                                                try {
                                                    exoPlayer?.playbackParameters = PlaybackParameters(playbackSpeed)
                                                } catch (_: Exception) {}
                                                isHolding2x = false
                                            }
                                            if (isInteractingVolume) isInteractingVolume = false
                                            if (isInteractingBrightness) isInteractingBrightness = false
                                            if (isSwipeSeeking) {
                                                isSwipeSeeking = false
                                                swipeSeekDeltaMs = 0L
                                            }
                                            dragMode = PlayerDragMode.PINCH_OR_MULTI
                                            hasDragged = true

                                            val p1 = pressedPointers[0].position
                                            val p2 = pressedPointers[1].position
                                            val span = kotlin.math.hypot(p1.x - p2.x, p1.y - p2.y)
                                            val centroidY = (p1.y + p2.y) / 2f

                                            if (initialPinchSpan <= 0f) {
                                                initialPinchSpan = span
                                                twoFingerStartY = centroidY
                                            } else if (!pinchTriggered && currentGestureSettings.masterEnabled && currentGestureSettings.pinchToZoomEnabled) {
                                                val spanRatio = if (initialPinchSpan > 0f) span / initialPinchSpan else 1f
                                                val dragYDelta = twoFingerStartY - centroidY

                                                if (spanRatio > 1.18f || dragYDelta > 50.dp.toPx()) {
                                                    pinchTriggered = true
                                                    com.nyyrox.aniverse.util.AppHaptics.tick(context)
                                                    val nextMode = when (resizeMode) {
                                                        AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                                        else -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                    }
                                                    notifyFitChange(nextMode)
                                                } else if (spanRatio < 0.82f || dragYDelta < -50.dp.toPx()) {
                                                    pinchTriggered = true
                                                    com.nyyrox.aniverse.util.AppHaptics.tick(context)
                                                    val nextMode = when (resizeMode) {
                                                        AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                                    }
                                                    notifyFitChange(nextMode)
                                                }
                                            }
                                            event.changes.forEach { try { it.consume() } catch (_: Exception) {} }
                                            continue
                                        }

                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            break
                                        }
                                        if (!hasDragged && change.isConsumed) {
                                            hold2xJob.cancel()
                                            if (isHolding2x) {
                                                try {
                                                    exoPlayer?.playbackParameters = PlaybackParameters(playbackSpeed)
                                                } catch (_: Exception) {}
                                                isHolding2x = false
                                            }
                                            return@awaitEachGesture
                                        }
                                        val deltaX = change.position.x - startX
                                        val deltaY = startY - change.position.y
                                        val deltaYDown = change.position.y - startY
                                        lastDragYDown = deltaYDown

                                        if (!hasDragged && dragMode == PlayerDragMode.NONE) {
                                            val g = currentGestureSettings
                                            val decision = PlayerGesturePlugin.decideDragGesture(
                                                startX = startX,
                                                deltaX = deltaX,
                                                deltaYUp = deltaY,
                                                containerWidthPx = size.width.toFloat(),
                                                touchSlopPx = touchSlopPx,
                                                isFullscreen = currentIsFullscreen,
                                                canCollapseToMiniPlayer = currentOnCollapseToMiniPlayer != null,
                                                masterEnabled = g.masterEnabled,
                                                volumeEnabled = g.volumeEnabled,
                                                brightnessEnabled = g.brightnessEnabled,
                                                swipeSeekEnabled = g.swipeSeekEnabled
                                            )
                                            if (decision.locked) {
                                                hasDragged = true
                                                dragMode = decision.mode
                                                hold2xJob.cancel()
                                                if (isHolding2x) {
                                                    try {
                                                        exoPlayer?.playbackParameters = PlaybackParameters(playbackSpeed)
                                                    } catch (_: Exception) {}
                                                    isHolding2x = false
                                                }
                                                when (dragMode) {
                                                    PlayerDragMode.COLLAPSE_TO_MINI -> {
                                                        showControls = false
                                                    }
                                                    PlayerDragMode.VOLUME -> {
                                                        isInteractingVolume = true
                                                        isSwipeSeeking = false
                                                        swipeSeekDeltaMs = 0L
                                                    }
                                                    PlayerDragMode.BRIGHTNESS -> {
                                                        isInteractingBrightness = true
                                                        isSwipeSeeking = false
                                                        swipeSeekDeltaMs = 0L
                                                    }
                                                    else -> Unit
                                                }
                                            }
                                        }

                                        if (hasDragged) {
                                            if (dragMode == PlayerDragMode.COLLAPSE_TO_MINI &&
                                                !currentIsFullscreen &&
                                                currentOnCollapseToMiniPlayer != null
                                            ) {
                                                try { change.consume() } catch (_: Exception) {}
                                                val currentRootY = exoSurfaceCoordinates?.localToRoot(change.position)?.y ?: change.position.y
                                                val currentDragY = (currentRootY - rootStartY).coerceAtLeast(0f)
                                                lastDragYDown = currentDragY
                                                currentOnDragDownDelta?.invoke(currentDragY)
                                            } else if (dragMode == PlayerDragMode.EXPAND_TO_FULLSCREEN && !currentIsFullscreen) {
                                                try { change.consume() } catch (_: Exception) {}
                                                val dragUp = (-deltaYDown).coerceAtLeast(0f)
                                                swipeUpZoomProgress = (dragUp / 180f).coerceIn(0f, 1f)
                                            } else if (dragMode != PlayerDragMode.NONE) {
                                                try { change.consume() } catch (_: Exception) {}
                                                when (dragMode) {
                                                    PlayerDragMode.HORIZONTAL_SEEK -> {
                                                        // Horizontal Seek (works across entire player width)
                                                        if (currentIsPartyGuest) {
                                                            isSwipeSeeking = false
                                                        } else {
                                                            val dur = durationMs.coerceAtLeast(0L)
                                                            val maxSwipeMs = if (dur > 0L) minOf(180_000L, dur / 3L).coerceAtLeast(60_000L) else 90_000L
                                                            val frac = (deltaX / seekSpanWidthPx).coerceIn(-1.5f, 1.5f)
                                                            val deltaMs = (frac * maxSwipeMs).toLong()
                                                            val targetMs = if (dur > 0L) {
                                                                (initialSeekPosMs + deltaMs).coerceIn(0L, dur)
                                                            } else {
                                                                (initialSeekPosMs + deltaMs).coerceAtLeast(0L)
                                                            }
                                                            swipeSeekDeltaMs = deltaMs
                                                            swipeSeekTargetMs = targetMs
                                                            isSwipeSeeking = true
                                                        }
                                                    }
                                                    PlayerDragMode.VOLUME -> {
                                                        // Right side drag: adjusts Volume
                                                        isSwipeSeeking = false
                                                        isInteractingVolume = true
                                                        val dragFraction = deltaY / verticalGestureSpanPx
                                                        val prevVol = currentVolumeFraction
                                                        val newVol = (startVol + dragFraction).coerceIn(0f, 1f)
                                                        if ((prevVol < 1f && newVol >= 1f) || (prevVol > 0f && newVol <= 0f)) {
                                                            com.nyyrox.aniverse.util.AppHaptics.tick(context)
                                                        }
                                                        PlayerGesturePlugin.setVolumeFraction(context, newVol)
                                                        currentVolumeFraction = newVol
                                                        showVolumeHud = true
                                                        showBrightnessHud = false
                                                        hudResetTrigger++
                                                    }
                                                    PlayerDragMode.BRIGHTNESS -> {
                                                        // Left side drag: adjusts Brightness
                                                        isSwipeSeeking = false
                                                        isInteractingBrightness = true
                                                        val dragFraction = deltaY / verticalGestureSpanPx
                                                        val newBright = (startBright + dragFraction).coerceIn(0.01f, 1f)
                                                        PlayerGesturePlugin.setBrightnessFraction(activity, newBright)
                                                        currentBrightnessFraction = newBright
                                                        showBrightnessHud = true
                                                        showVolumeHud = false
                                                        hudResetTrigger++
                                                    }
                                                    else -> Unit
                                                }
                                            }
                                        }
                                    }

                                    if (dragMode == PlayerDragMode.PINCH_OR_MULTI || pinchTriggered) {
                                        return@awaitEachGesture
                                    }

                                    if (dragMode == PlayerDragMode.COLLAPSE_TO_MINI) {
                                        if (!currentIsFullscreen && currentOnCollapseToMiniPlayer != null) {
                                            val finalDragY = lastDragYDown.coerceAtLeast(0f)
                                            val releaseHandler = currentOnDragDownRelease
                                            if (releaseHandler != null) {
                                                releaseHandler.invoke(finalDragY)
                                            } else if (finalDragY > 70.dp.toPx()) {
                                                currentOnCollapseToMiniPlayer?.invoke()
                                            }
                                        }
                                        return@awaitEachGesture
                                    }

                                    if (dragMode == PlayerDragMode.EXPAND_TO_FULLSCREEN) {
                                        if (!currentIsFullscreen && -lastDragYDown > 48.dp.toPx()) {
                                            swipeUpZoomProgress = 1f
                                            onToggleFullscreen()
                                        } else {
                                            swipeUpZoomProgress = 0f
                                        }
                                        return@awaitEachGesture
                                    }

                                    isInteractingVolume = false
                                    isInteractingBrightness = false
                                    hold2xJob.cancel()
                                    if (isHolding2x) {
                                        try {
                                            exoPlayer?.playbackParameters = PlaybackParameters(playbackSpeed)
                                        } catch (_: Exception) {}
                                        isHolding2x = false
                                        return@awaitEachGesture
                                    }

                                    if (dragMode == PlayerDragMode.HORIZONTAL_SEEK && isSwipeSeeking) {
                                        try {
                                            val p = exoPlayer
                                            if (p != null && p.playbackState == Player.STATE_READY && !p.isCurrentMediaItemSeekable) {
                                                if (!hasShownUnseekableHint) {
                                                    hasShownUnseekableHint = true
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        "This mirror doesn't support seeking — switch mirror in Quality or Server",
                                                        android.widget.Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            } else {
                                                PlayerPlaybackPlugin.seekTo(p, swipeSeekTargetMs)
                                                currentPositionMs = swipeSeekTargetMs
                                            }
                                        } catch (_: Exception) {}
                                        isSwipeSeeking = false
                                        controlsTimeoutKey++
                                        return@awaitEachGesture
                                    }

                                    if (!hasDragged) {
                                        val now = System.currentTimeMillis()
                                        val isConsecutive = (now - lastTapTime < 340L) && (kotlin.math.abs(startX - lastTapX) < doubleTapMaxDistancePx)

                                        if (isConsecutive) {
                                            val g = currentGestureSettings
                                            val doubleTapSeekAllowed = g.masterEnabled && g.doubleTapSeekEnabled

                                            if ((isRightSide || isLeftSide) && doubleTapSeekAllowed) {
                                                if (currentIsPartyGuest) {
                                                    android.widget.Toast.makeText(context, "Playback timestamp is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                                    return@awaitEachGesture
                                                }
                                                singleTapJob?.cancel()
                                                singleTapJob = null
                                                lastTapTime = now
                                                lastTapX = startX

                                                exoPlayer?.let { player ->
                                                    if (player.playbackState == Player.STATE_READY && !player.isCurrentMediaItemSeekable) {
                                                        if (!hasShownUnseekableHint) {
                                                            hasShownUnseekableHint = true
                                                            android.widget.Toast.makeText(
                                                                context,
                                                                "This mirror doesn't support seeking — switch mirror in Quality or Server",
                                                                android.widget.Toast.LENGTH_LONG
                                                            ).show()
                                                        }
                                                    } else {
                                                        try {
                                                            if (isRightSide) {
                                                                PlayerPlaybackPlugin.seekBy(player, 10000L)
                                                                if (doubleTapSide == "RIGHT") {
                                                                    accumulatedSeekSeconds += 10
                                                                } else {
                                                                    accumulatedSeekSeconds = 10
                                                                }
                                                                doubleTapSide = "RIGHT"
                                                            } else {
                                                                PlayerPlaybackPlugin.seekBy(player, -10000L)
                                                                if (doubleTapSide == "LEFT") {
                                                                    accumulatedSeekSeconds += 10
                                                                } else {
                                                                    accumulatedSeekSeconds = 10
                                                                }
                                                                doubleTapSide = "LEFT"
                                                            }
                                                            doubleTapTriggerKey++
                                                            controlsTimeoutKey++
                                                            val curKey = doubleTapTriggerKey
                                                            scope.launch {
                                                                delay(1200)
                                                                if (doubleTapTriggerKey == curKey) {
                                                                    doubleTapSide = null
                                                                    accumulatedSeekSeconds = 0
                                                                    controlsTimeoutKey++
                                                                }
                                                            }
                                                        } catch (_: Exception) {}
                                                    }
                                                }
                                            } else if (!isRightSide && !isLeftSide) {
                                                // Center double-tap: Toggle Play / Pause video
                                                singleTapJob?.cancel()
                                                singleTapJob = null
                                                lastTapTime = now
                                                lastTapX = startX

                                                controlsTimeoutKey++
                                                PlayerPlaybackPlugin.togglePlayPause(exoPlayer, context)
                                            } else {
                                                // Double-tap seek disabled on sides: treat as normal single tap
                                                lastTapTime = now
                                                lastTapX = startX
                                                singleTapJob?.cancel()
                                                singleTapJob = scope.launch {
                                                    delay(340L)
                                                    isAutoHideTransition = false
                                                    showControls = !showControls
                                                    controlsTimeoutKey++
                                                }
                                            }
                                        } else {
                                            lastTapTime = now
                                            lastTapX = startX
                                            singleTapJob?.cancel()
                                            singleTapJob = scope.launch {
                                                delay(340L)
                                                isAutoHideTransition = false
                                                showControls = !showControls
                                                controlsTimeoutKey++
                                            }
                                        }
                                    }
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (_: Exception) {}
                            }
                        }
                ) {
                    key(useHdrSurface) {
                        val playerLayoutRes = if (useHdrSurface) {
                            com.nyyrox.aniverse.R.layout.cine_player_surface
                        } else {
                            com.nyyrox.aniverse.R.layout.cine_player_texture
                        }
                        AndroidView(
                            modifier = Modifier
                                .fillMaxSize()
                                .onSizeChanged { glassBackdrop.hostWidth = it.width },
                            factory = { ctx ->
                                (LayoutInflater.from(ctx).inflate(playerLayoutRes, null, false) as PlayerView).apply {
                                    playerViewRef = this
                                    useController = false
                                    this.resizeMode = resizeMode
                                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    findViewById<View>(androidx.media3.ui.R.id.exo_shutter)?.visibility = View.GONE
                                    player = exoPlayer
                                    subtitleView?.visibility = View.GONE
                                    subtitleView?.alpha = 0f
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    post {
                                        if (!useHdrSurface && !videoFilters.isDefault) {
                                            applyVideoEffects(this, videoFilters)
                                        }
                                        if (!useHdrSurface) {
                                            applyUpscaler(this, upscaleLevel)
                                        }
                                        refreshStreamInfo(exoPlayer)
                                    }
                                }
                            },
                            update = { view ->
                                playerViewRef = view
                                if (view.player !== exoPlayer) {
                                    view.player = exoPlayer
                                }
                                view.resizeMode = resizeMode
                                if (!useHdrSurface && !videoFilters.isDefault) {
                                    applyVideoEffects(view, videoFilters)
                                }
                                if (!useHdrSurface) {
                                    applyUpscaler(view, upscaleLevel)
                                }
                                // Hide basic Android SubtitleView whenever player UI caption is shown
                                if (isCaptionsEnabled && activeCuesText != null) {
                                    view.subtitleView?.visibility = View.GONE
                                    view.subtitleView?.alpha = 0f
                                    view.subtitleView?.setCues(emptyList())
                                } else {
                                    view.subtitleView?.visibility = View.GONE
                                    view.subtitleView?.alpha = 0f
                                }
                            },
                            onRelease = { view ->
                                if (view.player === exoPlayer) {
                                    view.player = null
                                }
                            }
                        )
                    }


                    val volumeInteractingScale by animateFloatAsState(
                        targetValue = if (isInteractingVolume) 1.12f else 1.0f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        label = "volumeInteractingScale"
                    )
                    val brightnessInteractingScale by animateFloatAsState(
                        targetValue = if (isInteractingBrightness) 1.12f else 1.0f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        label = "brightnessInteractingScale"
                    )

                    // Volume toast — glass pill, top-center, appears on volume gesture with interactive zoom
                    AnimatedVisibility(
                        visible = showVolumeHud && !isInPip,
                        enter = fadeIn(tween(120)) + slideInVertically(tween(160, easing = FastOutSlowInEasing)) { -it / 2 },
                        exit = fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 2 },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp)
                            .scale(volumeInteractingScale)
                    ) {
                        CinePillIndicator(
                            fraction = currentVolumeFraction,
                            icon = when {
                                currentVolumeFraction <= 0.01f -> androidx.compose.material.icons.Icons.AutoMirrored.Rounded.VolumeOff
                                currentVolumeFraction < 0.5f -> androidx.compose.material.icons.Icons.AutoMirrored.Rounded.VolumeDown
                                else -> androidx.compose.material.icons.Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            label = "Volume"
                        )
                    }

                    // Brightness toast — glass pill, top-center, appears on brightness gesture with interactive zoom
                    AnimatedVisibility(
                        visible = showBrightnessHud && !isInPip,
                        enter = fadeIn(tween(120)) + slideInVertically(tween(160, easing = FastOutSlowInEasing)) { -it / 2 },
                        exit = fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 2 },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp)
                            .scale(brightnessInteractingScale)
                    ) {
                        CinePillIndicator(
                            fraction = currentBrightnessFraction,
                            icon = when {
                                currentBrightnessFraction < 0.35f -> androidx.compose.material.icons.Icons.Rounded.BrightnessLow
                                currentBrightnessFraction < 0.7f -> androidx.compose.material.icons.Icons.Rounded.BrightnessMedium
                                else -> androidx.compose.material.icons.Icons.Rounded.BrightnessHigh
                            },
                            label = "Brightness"
                        )
                    }

                    // UP NEXT POPUP (Triggers 11 seconds before episode ends when Next Episode Preview is enabled)
                    val remainingMs = (durationMs - currentPositionMs).coerceAtLeast(0L)
                    val isNearEnd = durationMs > 0L && remainingMs in 1000L..11_000L && currentPositionMs > 15_000L

                    // Smooth animated progress timeline across 11 seconds
                    val targetProgress = if (durationMs > 0L) (1f - (remainingMs.toFloat() / 11_000f)).coerceIn(0f, 1f) else 0f
                    val smoothProgress by animateFloatAsState(
                        targetValue = targetProgress,
                        animationSpec = tween(durationMillis = 400, easing = LinearEasing),
                        label = "UpNextSmoothProgress"
                    )
                    val timeLeftSeconds = (remainingMs / 1000L).coerceIn(0L, 11L)

                    AnimatedVisibility(
                        visible = nextEpisodePreviewEnabled && !isMovie && !isTrailerMode && isNearEnd && hasNextEpisode && !isUpNextCanceled && !isInPip,
                        enter = fadeIn(animationSpec = tween(350, easing = FastOutSlowInEasing)) +
                                slideInVertically(initialOffsetY = { it / 2 }, animationSpec = tween(400, easing = FastOutSlowInEasing)) +
                                scaleIn(initialScale = 0.92f, animationSpec = tween(400, easing = FastOutSlowInEasing)),
                        exit = fadeOut(animationSpec = tween(250)) +
                               slideOutVertically(targetOffsetY = { it / 3 }, animationSpec = tween(250)) +
                               scaleOut(targetScale = 0.95f, animationSpec = tween(250)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(bottom = if (showControls) 120.dp else 32.dp, end = 24.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 300.dp)
                                .cineFrostedSurface(RoundedCornerShape(14.dp))
                        ) {
                            Column(modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (autoPlayNextEnabled) "Up next in ${timeLeftSeconds}s" else "Up next",
                                        color = Color(0x99FFFFFF),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    androidx.compose.material3.IconButton(
                                        onClick = { isUpNextCanceled = true },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0x99FFFFFF), modifier = Modifier.size(14.dp))
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(end = 4.dp)
                                ) {
                                    if (nextEpisodeImage != null) {
                                        AsyncImage(
                                            model = nextEpisodeImage,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(80.dp, 45.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF121214)),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isSeries) "Season $season · Episode ${episode + 1}" else "Episode ${episode + 1}",
                                            color = Color(0x99FFFFFF),
                                            fontSize = 11.sp
                                        )
                                        Text(
                                            text = nextEpisodeTitle ?: "Next Episode",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { isUpNextCanceled = true },
                                        modifier = Modifier.weight(1f).height(34.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(0.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0x1AFFFFFF),
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Text("Dismiss", fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                    }
                                    Button(
                                        onClick = {
                                            if (!isNextTriggered) {
                                                isNextTriggered = true
                                                onNextEpisode()
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(34.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(0.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = OttPrimary,
                                            contentColor = Color.Black
                                        )
                                    ) {
                                        Text("Play now", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.Black)
                                    }
                                }
                            }

                            if (autoPlayNextEnabled) {
                                LinearProgressIndicator(
                                    progress = smoothProgress,
                                    modifier = Modifier.fillMaxWidth().height(2.dp),
                                    color = OttPrimary,
                                    trackColor = Color(0x1AFFFFFF)
                                )
                                LaunchedEffect(remainingMs, isPlaying, isNextTriggered) {
                                    if (!isNextTriggered && isPlaying && currentPositionMs > 15_000L && remainingMs in 1L..1000L) {
                                        isNextTriggered = true
                                        onNextEpisode()
                                    }
                                }
                            }
                        }
                    }

                    // Double-tap Seek Wave Overlay (Right: Forward)
                    AnimatedVisibility(
                        visible = doubleTapSide == "RIGHT" && !isInPip,
                        enter = fadeIn(tween(120)),
                        exit = fadeOut(tween(300)),
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        DoubleTapSeekOverlay(
                            isForward = true,
                            accumulatedSeconds = accumulatedSeekSeconds,
                            triggerKey = doubleTapTriggerKey,
                            transitionStyle = playerCustomization.themePack.seekTransitionStyle
                        )
                    }

                    // Double-tap Seek Wave Overlay (Left: Rewind)
                    AnimatedVisibility(
                        visible = doubleTapSide == "LEFT" && !isInPip,
                        enter = fadeIn(tween(120)),
                        exit = fadeOut(tween(300)),
                        modifier = Modifier.align(Alignment.CenterStart)
                    ) {
                        DoubleTapSeekOverlay(
                            isForward = false,
                            accumulatedSeconds = accumulatedSeekSeconds,
                            triggerKey = doubleTapTriggerKey,
                            transitionStyle = playerCustomization.themePack.seekTransitionStyle
                        )
                    }

                    // 2X Speed Hold Indicator (Mochy frosted capsule)
                    AnimatedVisibility(
                        visible = isHolding2x && !isInPip,
                        enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.92f, animationSpec = tween(120)),
                        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f, animationSpec = tween(140)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 18.dp)
                    ) {
                        val holdPulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "hold2x")
                        val arrowShift by holdPulse.animateFloat(
                            initialValue = -2f,
                            targetValue = 3f,
                            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                animation = tween(420),
                                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                            ),
                            label = "hold2xShift"
                        )
                        val arrowAlpha by holdPulse.animateFloat(
                            initialValue = 0.55f,
                            targetValue = 1f,
                            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                animation = tween(420),
                                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                            ),
                            label = "hold2xAlpha"
                        )
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xCC141416))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "2×",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Rounded.FastForward,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = arrowAlpha),
                                modifier = Modifier
                                    .size(14.dp)
                                    .offset(x = arrowShift.dp)
                            )
                        }
                    }

                    // Swipe Seek Floating HUD (Mochy frosted capsule at Center while dragging)
                    AnimatedVisibility(
                        visible = isSwipeSeeking && !isInPip,
                        enter = fadeIn(tween(100)) + scaleIn(tween(100)),
                        exit = fadeOut(tween(180)) + scaleOut(tween(180)),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .zIndex(100f)
                    ) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xE6141416))
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (swipeSeekDeltaMs >= 0) {
                                        androidx.compose.material.icons.Icons.Rounded.FastForward
                                    } else {
                                        androidx.compose.material.icons.Icons.Rounded.FastRewind
                                    },
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "${if (swipeSeekDeltaMs >= 0) "+" else ""}${swipeSeekDeltaMs / 1000}s",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                            Text(
                                text = "${formatTime(swipeSeekTargetMs, durationMs >= 3600_000L)} / ${formatTime(durationMs, durationMs >= 3600_000L)}",
                                color = Color(0xFF9A9AA0),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }

                    // Active Subtitle / Caption Overlay
                    if (isCaptionsEnabled && activeCuesText != null) {
                        val rawOriginal = if (translationTargetLangCode != null) (translatedCueText ?: activeCuesText!!) else activeCuesText!!
                        val rawText = fixCaptionMojibake(rawOriginal)
                        val displayText = if (captionConfig.isUppercase) rawText.uppercase() else rawText
                        val fontFam = resolveFontFamily(captionConfig.fontFamilyName)
                        val effectiveSp = if (isInPip) (captionConfig.fontSizeSp * captionConfig.sizeScale * 0.75f).sp else (captionConfig.fontSizeSp * captionConfig.sizeScale).sp
                        val fontWeight = if (captionConfig.isBold) FontWeight.Bold else FontWeight.Normal
                        val fontStyle = if (captionConfig.isItalic) FontStyle.Italic else FontStyle.Normal
                        val letterSpacing = captionConfig.letterSpacingSp.sp

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = if (isInPip) 6.dp else if (showControls) maxOf(captionConfig.bottomPaddingDp.dp, with(androidx.compose.ui.platform.LocalDensity.current) { bottomBarHeightPx.toDp() } + 8.dp) else captionConfig.bottomPaddingDp.dp)
                                .padding(horizontal = if (isInPip) 8.dp else 24.dp)
                                .then(
                                    if (captionConfig.hasBgBox && captionConfig.bgAlpha > 0f) {
                                        Modifier
                                            .clip(RoundedCornerShape(captionConfig.boxCornerRadiusDp.dp))
                                            .background(captionConfig.bgColor.copy(alpha = captionConfig.bgAlpha))
                                            .padding(horizontal = if (isInPip) 6.dp else 12.dp, vertical = if (isInPip) 2.dp else 5.dp)
                                    } else Modifier
                                )
                        ) {
                            if (captionConfig.hasStroke && captionConfig.strokeWidth > 0f) {
                                Text(
                                    text = displayText,
                                    fontFamily = fontFam,
                                    fontSize = effectiveSp,
                                    fontWeight = fontWeight,
                                    fontStyle = fontStyle,
                                    letterSpacing = letterSpacing,
                                    textAlign = TextAlign.Center,
                                    style = LocalTextStyle.current.copy(
                                        color = captionConfig.strokeColor,
                                        drawStyle = Stroke(
                                            width = if (isInPip) (captionConfig.strokeWidth * 0.75f) else captionConfig.strokeWidth,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                )
                            }
                            Text(
                                text = displayText,
                                color = captionConfig.textColor.copy(alpha = captionConfig.textAlpha),
                                fontFamily = fontFam,
                                fontSize = effectiveSp,
                                fontWeight = fontWeight,
                                fontStyle = fontStyle,
                                letterSpacing = letterSpacing,
                                textAlign = TextAlign.Center,
                                style = if (captionConfig.hasShadow) {
                                    LocalTextStyle.current.copy(
                                        shadow = Shadow(
                                            color = Color.Black,
                                            offset = Offset(2f, 2f),
                                            blurRadius = 4f
                                        )
                                    )
                                } else LocalTextStyle.current
                            )
                        }
                    }

                    // AniSkip Interactive Intro/Outro Skip Button
                    AnimatedVisibility(
                        visible = activeSkipInterval != null && !isInPip,
                        enter = fadeIn() + slideInHorizontally { it / 2 },
                        exit = fadeOut() + slideOutHorizontally { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(bottom = if (showControls) 86.dp else 24.dp, end = 16.dp)
                    ) {
                        activeSkipInterval?.let { interval ->
                            val normType = interval.skipType.lowercase(Locale.US)
                            val isOutroType = normType == "ed" || normType == "mixed-ed" || normType == "outro" || normType == "credits"
                            val label = when (normType) {
                                "op", "mixed-op", "intro" -> "Skip Intro"
                                "ed", "mixed-ed", "outro", "credits" -> "Skip Outro"
                                "recap" -> "Skip Recap"
                                "preview" -> "Skip Preview"
                                else -> "Skip"
                            }

                            CxPill(
                                onClick = {
                                    val p = exoPlayer
                                    if (p != null && p.playbackState == Player.STATE_READY && !p.isCurrentMediaItemSeekable) {
                                        if (isOutroType && hasNextNow && !isNextTriggered) {
                                            isNextTriggered = true
                                            onNextNow()
                                        } else {
                                            android.widget.Toast.makeText(
                                                context,
                                                "This mirror doesn't support seeking — switch mirror in Quality or Server",
                                                android.widget.Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    } else {
                                        val dur = p?.duration ?: durationMs
                                        if (isOutroType && dur > 0L && interval.endTimeMs >= dur - 1500L && hasNextNow && !isNextTriggered) {
                                            isNextTriggered = true
                                            onNextNow()
                                        } else {
                                            val target = if (dur > 0L) {
                                                minOf(interval.endTimeMs + 200L, (dur - 400L).coerceAtLeast(interval.startTimeMs))
                                            } else {
                                                interval.endTimeMs + 200L
                                            }
                                            PlayerPlaybackPlugin.seekTo(p, target)
                                        }
                                    }
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.FastForward,
                                        contentDescription = label,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }
                        }
                    }

                    // Cinematic Content Advisory (on stream start) & Pause Metadata Overlay
                    CinePauseAdvisoryOverlay(
                        title = title,
                        season = season,
                        episode = episode,
                        episodeTitle = episodeTitle,
                        isPlaying = isPlaying,
                        showControls = showControls,
                        isInitialLoading = isInitialLoading,
                        hasStartedPlayback = hasStartedPlayback,
                        isScreenLocked = isScreenLocked,
                        isInPip = isInPip,
                        anilistId = anilistId,
                        isMovie = props.isMovie,
                        logoUrl = props.logoUrl,
                        episodeDescription = props.overview,
                        year = props.metaYear,
                        rating = props.metaRating,
                        genres = props.metaGenres,
                        cast = props.metaCast
                    )

                    // Floating Lock Pill disabled — lock/unlock now stays in-place in CineMochyBottomBar
                    if (false) {
                    AnimatedVisibility(
                        visible = isScreenLocked && showUnlockPrompt && !isInPip,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)),
                        exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.92f, animationSpec = tween(200)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val pillW = 176.dp
                            val pillH = 44.dp
                            val xPos = (maxWidth * (lockXFraction + playerCustomization.hudLayout.lockDeltaX) - pillW / 2)
                                .coerceIn(12.dp, (maxWidth - pillW - 12.dp).coerceAtLeast(12.dp))
                            val yPos = (maxHeight * (lockYFraction + playerCustomization.hudLayout.lockDeltaY))
                                .coerceIn(12.dp, (maxHeight - pillH - 12.dp).coerceAtLeast(12.dp))

                            Row(
                                modifier = Modifier
                                    .offset(x = xPos, y = yPos)
                                    .scale(playerCustomization.hudLayout.lockScale)
                                    .height(pillH)
                                    .pointerInput(Unit) {
                                        detectDragGestures(
                                            onDragEnd = {
                                                val newPlacement = playerCustomization.placement.copy(
                                                    lockAnchor = LockScreenAnchor.CUSTOM_FREEHAND,
                                                    lockCustomXFraction = lockXFraction,
                                                    lockCustomYFraction = lockYFraction
                                                )
                                                val updated = playerCustomization.copy(placement = newPlacement)
                                                playerCustomization = updated
                                                storageManager.saveCinePlayerCustomization(updated)
                                            }
                                        ) { change, dragAmount ->
                                            change.consume()
                                            val newX = lockXFraction + (dragAmount.x / size.width.toFloat())
                                            val newY = lockYFraction + (dragAmount.y / size.height.toFloat())
                                            lockXFraction = newX.coerceIn(0.08f, 0.92f)
                                            lockYFraction = newY.coerceIn(0.06f, 0.90f)
                                        }
                                    }
                                    .clickable {
                                        com.nyyrox.aniverse.util.AppHaptics.tick(context)
                                        isScreenLocked = false
                                        showControls = true
                                        showUnlockPrompt = false
                                        controlsTimeoutKey++
                                    }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = when (playerCustomization.icons.lockStyle) {
                                        LockIconStyle.SLEEK_PADLOCK -> Icons.Default.Lock
                                        LockIconStyle.HEX_KEY -> Icons.Default.Lock
                                        LockIconStyle.TECH_SHIELD -> Icons.Default.CheckCircle
                                        LockIconStyle.MINIMAL_RING -> Icons.Default.PlayCircle
                                    },
                                    contentDescription = "Unlock Screen",
                                    tint = themePalette.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Locked · Tap to unlock",
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    style = LocalTextStyle.current.copy(
                                        shadow = Shadow(
                                            color = Color.Black.copy(alpha = 0.90f),
                                            offset = Offset(1f, 1.5f),
                                            blurRadius = 6f
                                        )
                                    )
                                )
                            }
                        }
                    }
                    }

                    // Resumed playback indicator (Clean Transparent Background)
                    if (!isInPip) {
                        resumeToastText?.let { rText ->
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 24.dp)
                                    .padding(horizontal = 16.dp, vertical = 7.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.History, contentDescription = null, tint = themePalette.primary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = rText,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        style = LocalTextStyle.current.copy(
                                            shadow = Shadow(
                                                color = Color.Black.copy(alpha = 0.85f),
                                                offset = Offset(1f, 1f),
                                                blurRadius = 4f
                                            )
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Aspect ratio / Fit Mode change notification HUD (Clean Transparent Background)
                    if (!isInPip) {
                        fitNotificationText?.let { fText ->
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 24.dp)
                                    .padding(horizontal = 16.dp, vertical = 7.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AspectRatio, contentDescription = null, tint = themePalette.primary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = fText,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        style = LocalTextStyle.current.copy(
                                            shadow = Shadow(
                                                color = Color.Black.copy(alpha = 0.85f),
                                                offset = Offset(1f, 1f),
                                                blurRadius = 4f
                                            )
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Playback Error Details Card
                    if (!isInPip) {
                        playbackErrorCode?.let { errCode ->
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 20.dp)
                                    .cineFrostedSurface(RoundedCornerShape(16.dp))
                                    .padding(horizontal = 20.dp, vertical = 18.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.widthIn(max = 360.dp)
                                ) {
                                    // Error icon
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x20FFFFFF)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Text(
                                        text = "Playback Failed",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )

                                    // Error code badge
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0x25FFFFFF))
                                            .border(0.5.dp, Color(0x35FFFFFF), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = errCode,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFFF8A80),
                                            textAlign = TextAlign.Center
                                        )
                                    }

                                    // Issue details
                                    playbackErrorInfo?.let { info ->
                                        Text(
                                            text = info,
                                            fontSize = 12.sp,
                                            color = Color(0xFFD0D4DC),
                                            textAlign = TextAlign.Center,
                                            maxLines = 4,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(Modifier.height(4.dp))

                                    // Action Controls: Retry & Dismiss
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Retry Button
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(themePalette.primary)
                                                .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                                                .clickable {
                                                    playbackErrorCode = null
                                                    playbackErrorInfo = null
                                                    if (isEffectiveLive && props.onRefreshLiveStream != null) {
                                                        props.onRefreshLiveStream.invoke()
                                                    } else {
                                                        if (isEffectiveLive) exoPlayer?.seekToDefaultPosition()
                                                        exoPlayer?.prepare()
                                                        exoPlayer?.play()
                                                    }
                                                }
                                                .padding(horizontal = 16.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Retry", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                        }

                                        // Direct Web Player Fallback Button
                                        if (!isDirectStream) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color(0x2210B981))
                                                    .border(1.dp, Color(0xFF10B981), RoundedCornerShape(10.dp))
                                                    .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        playbackErrorCode = null
                                                        playbackErrorInfo = null
                                                        engineMode = PlayerEngineMode.IFRAME_FALLBACK
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Web Player", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }

                                        // Dismiss Button
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(10.dp))
                                                .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                                                .clickable {
                                                    playbackErrorCode = null
                                                    playbackErrorInfo = null
                                                }
                                                .padding(horizontal = 16.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                         ) {
                                             Text("Dismiss", fontSize = 12.sp, color = Color.White)
                                         }
                                    }
                                }
                            }
                        }
                    }

                    // Active Chromecast Overlay Card (local ExoPlayer paused while streaming to TV)
                    if (castState.isConnected && !isInPip && !isTrailerMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xF0080B12)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x2610B981))
                                        .border(1.dp, Color(0x5510B981), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CastConnected,
                                        contentDescription = null,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Text(
                                    text = "CASTING TO ${(castState.deviceName ?: "TV").uppercase(Locale.US)}",
                                    color = Color(0xFF10B981),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = castState.mediaTitle ?: title,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                val castSub = castState.mediaSubtitle ?: episodeTitle
                                if (!castSub.isNullOrBlank()) {
                                    Text(
                                        text = castSub,
                                        color = Color(0xFF94A3B8),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clickable { ZenkaiCastManager.seekBy(-10_000L) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Replay10, contentDescription = "Back 10s", tint = Color.White, modifier = Modifier.size(22.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clickable { ZenkaiCastManager.togglePlayPause() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (castState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (castState.isPlaying) "Pause" else "Play",
                                            tint = Color(0xFF10B981),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clickable { ZenkaiCastManager.seekBy(10_000L) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(22.dp))
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0x22FFFFFF))
                                            .clickable { showCastSheet = true }
                                            .padding(horizontal = 14.dp, vertical = 7.dp)
                                    ) {
                                        Text("Remote & Wi-Fi", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0x26EF4444))
                                            .border(1.dp, Color(0x55EF4444), RoundedCornerShape(10.dp))
                                            .clickable { ZenkaiCastManager.disconnect(stopMedia = true) }
                                            .padding(horizontal = 14.dp, vertical = 7.dp)
                                    ) {
                                        Text("Disconnect", color = Color(0xFFFCA5A5), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // Buffering Spinner
                    if ((isBuffering || !hasStartedPlayback) && streamUrl.isNotBlank() && !isInPip && !castState.isConnected) {
                        if (!hasStartedPlayback) {
                            CxLoader(
                                modifier = Modifier.align(Alignment.Center),
                                accentColor = playerCustomization.accentColor.resolvedColor(),
                                subtitle = if (isDirectStream) "Loading..." else null
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(42.dp),
                                color = playerCustomization.accentColor.resolvedColor(),
                                trackColor = Color.White.copy(alpha = 0.18f),
                                strokeWidth = 3.2.dp
                            )
                        }
                    }

                    // 1. Minimal VLC-style Vignette Scrim
                    AnimatedVisibility(
                        visible = showControls && !isScreenLocked && !isInPip,
                        enter = fadeIn(animationSpec = tween(140, easing = LinearEasing)),
                        exit = fadeOut(animationSpec = tween(120, easing = LinearEasing)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val overlayOpacity = playerCustomization.glass.overlayOpacity
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = (0.68f * overlayOpacity).coerceIn(0f, 1f)),
                                        0.24f to Color.Transparent,
                                        0.64f to Color.Transparent,
                                        1.0f to Color.Black.copy(alpha = (0.86f * overlayOpacity).coerceIn(0f, 1f))
                                    )
                                )
                        )
                    }

                    // 2. Minimal Top Controls (no bloated pill, no permanent info bar)
                    // Mochy Top Bar (replaces legacy top bar)
                    CineMochyTopBar(
                        visible = showControls && !isScreenLocked && !isInPip,
                        title = title,
                        season = season,
                        episode = episode,
                        isMovie = isMovie,
                        isSeries = isSeries,
                        isTrailerMode = isTrailerMode,
                        isFullscreen = isFullscreen,
                        isEffectiveLive = isEffectiveLive,
                        isSettingsOpen = showPlayerSettingsModal,
                        hasEpisodesSheet = !isTrailerMode && onSelectEpisode != null && maxEpisode > 1,
                        showEpisodesOverlay = showEpisodesOverlay,
                        showWatchPartyControls = isFullscreen && !isTrailerMode && props.watchPartyController != null,
                        isLiveChatAllowed = isLiveChatAllowed,
                        isLiveChatOpen = isLiveChatOpen,
                        unreadLiveChatCount = unreadLiveChatCount,
                        partyMicActive = partyMicActive,
                        onBack = onBack,
                        onToggleFullscreen = onToggleFullscreen,
                        onCollapseToMiniPlayer = onCollapseToMiniPlayer,
                        onToggleLiveChat = {
                            isLiveChatOpen = !isLiveChatOpen
                            controlsTimeoutKey++
                        },
                        onTogglePartyMic = {
                            val liveCtrl = props.watchPartyController
                            if (liveCtrl != null) {
                                controlsTimeoutKey++
                                if (partyMicActive) {
                                    liveCtrl.setMicEnabled(false)
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) liveCtrl.setMicEnabled(true)
                                    else liveMicPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        onToggleEpisodes = {
                            controlsTimeoutKey++
                            showEpisodesOverlay = !showEpisodesOverlay
                        },
                        onOpenSettings = {
                            activeSettingsTab = PlayerSettingsTab.MAIN
                            showPlayerSettingsModal = true
                            controlsTimeoutKey++
                        },
                        modifier = Modifier.align(Alignment.TopCenter)
                    )

                    if (false) {
                    val topBtnSize = if (glassCompact && !isFullscreen) 32.dp else 36.dp
                    val topIconSize = if (glassCompact && !isFullscreen) 18.dp else 20.dp
                    AnimatedVisibility(
                        visible = showControls && !isScreenLocked && !isInPip,
                        enter = fadeIn(tween(140, easing = LinearEasing)),
                        exit = fadeOut(tween(140, easing = LinearEasing)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = if (isFullscreen) 16.dp else 10.dp,
                                    vertical = if (isFullscreen) 10.dp else 8.dp
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Top-Left: Minimize (compact) OR Back + Title (fullscreen only)
                            Row(
                                modifier = Modifier.weight(1f, fill = false),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isTrailerMode) {
                                    CxIconButton(
                                        onClick = { if (isFullscreen) onToggleFullscreen() else onBack() },
                                        size = topBtnSize
                                    ) {
                                        Icon(
                                            imageVector = if (isFullscreen) Icons.Default.ArrowBack else Icons.Default.Close,
                                            contentDescription = if (isFullscreen) "Exit Fullscreen" else "Close",
                                            tint = Color.White,
                                            modifier = Modifier.size(topIconSize)
                                        )
                                    }
                                } else if (!isFullscreen && onCollapseToMiniPlayer != null) {
                                    CxIconButton(
                                        onClick = { onCollapseToMiniPlayer() },
                                        size = topBtnSize
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = "Minimize",
                                            tint = Color.White,
                                            modifier = Modifier.size(topIconSize)
                                        )
                                    }
                                } else if (isFullscreen) {
                                    CxIconButton(
                                        onClick = { onToggleFullscreen() },
                                        size = topBtnSize
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowBack,
                                            contentDescription = "Exit Fullscreen",
                                            tint = Color.White,
                                            modifier = Modifier.size(topIconSize)
                                        )
                                    }
                                }

                                if (isEffectiveLive) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFEF4444))
                                        )
                                        Text(
                                            text = "LIVE",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.7.sp
                                        )
                                    }
                                    if (isFullscreen) {
                                        Text(
                                            text = title,
                                            color = Color.White,
                                            fontSize = if (deviceProfile.isTablet || deviceProfile.isTv) 15.sp else 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(end = 12.dp)
                                        )
                                    }
                                } else if (isFullscreen && !isTrailerMode) {
                                    val fsSub = when {
                                        isMovie -> null
                                        isSeries -> "S$season · Ep $episode"
                                        else -> "Ep $episode"
                                    }
                                    val fsTitle = if (fsSub != null) "$title · $fsSub" else title
                                    Text(
                                        text = fsTitle,
                                        color = Color.White,
                                        fontSize = if (deviceProfile.isTablet || deviceProfile.isTv) 15.sp else 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(end = 12.dp)
                                    )
                                }
                            }

                            // Top-Right: minimal controls (Settings always; WatchParty chat/mic & Source Search in fullscreen)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isFullscreen && !isTrailerMode && props.watchPartyController != null) {
                                    val liveCtrl = props.watchPartyController
                                    if (isLiveChatAllowed) {
                                        Box {
                                            CxIconButton(
                                                onClick = {
                                                    isLiveChatOpen = !isLiveChatOpen
                                                    controlsTimeoutKey++
                                                },
                                                size = topBtnSize
                                            ) {
                                                Icon(
                                                    imageVector = if (isLiveChatOpen) Icons.Default.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                                                    contentDescription = "Live Chat",
                                                    tint = if (isLiveChatOpen) Color(0xFFE11D48) else Color.White,
                                                    modifier = Modifier.size(topIconSize)
                                                )
                                            }
                                            if (unreadLiveChatCount > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(top = 2.dp, end = 2.dp)
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFFE11D48))
                                                )
                                            }
                                        }
                                    }
                                    CxIconButton(
                                        onClick = {
                                            controlsTimeoutKey++
                                            if (partyMicActive) {
                                                liveCtrl.setMicEnabled(false)
                                            } else {
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) {
                                                    liveCtrl.setMicEnabled(true)
                                                } else {
                                                    liveMicPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            }
                                        },
                                        size = topBtnSize
                                    ) {
                                        Icon(
                                            imageVector = if (partyMicActive) Icons.Default.Mic else Icons.Default.MicOff,
                                            contentDescription = if (partyMicActive) "Mute Mic" else "Turn On Mic",
                                            tint = if (partyMicActive) Color(0xFF34D399) else Color.White,
                                            modifier = Modifier.size(topIconSize)
                                        )
                                    }
                                }

                                if (!isTrailerMode && onSelectEpisode != null && maxEpisode > 1) {
                                    CxIconButton(
                                        onClick = {
                                            controlsTimeoutKey++
                                            showEpisodesOverlay = !showEpisodesOverlay
                                        },
                                        size = topBtnSize
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.GridView,
                                            contentDescription = "Episodes",
                                            tint = if (showEpisodesOverlay) Color.White else Color.White.copy(alpha = 0.9f),
                                            modifier = Modifier.size(topIconSize)
                                        )
                                    }
                                }

                                CxIconButton(
                                    onClick = {
                                        activeSettingsTab = PlayerSettingsTab.MAIN
                                        showPlayerSettingsModal = true
                                        controlsTimeoutKey++
                                    },
                                    size = topBtnSize
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = "Settings",
                                        tint = Color.White,
                                        modifier = Modifier.size(topIconSize)
                                    )
                                }
                            }
                        }
                    }
                    }

                    // 3. Mochy Center Controls (borderless spring-shrink icons)
                    CineMochyCenterControls(
                        visible = (showControls || isSkipActive) && !isScreenLocked && !isInPip,
                        isAutoHideTransition = isAutoHideTransition,
                        isPlaying = isPlaying,
                        isFullscreen = isFullscreen,
                        isTabletOrTv = deviceProfile.isTablet || deviceProfile.isTv,
                        isTrailerMode = isTrailerMode,
                        isMovie = isMovie,
                        isEffectiveLive = isEffectiveLive,
                        isExoSeekable = isExoSeekable,
                        isPartyGuest = isPartyGuest,
                        hasPreviousEpisode = hasPreviousEpisode,
                        hasNextEpisode = hasNextEpisode,
                        onPreviousEpisode = {
                            if (isPartyGuest) {
                                android.widget.Toast.makeText(context, "Only the party host can change episodes", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                showControls = true
                                isAutoHideTransition = false
                                controlsTimeoutKey++
                                onPreviousEpisode()
                            }
                        },
                        onSeekBack10 = {
                            if (isPartyGuest) {
                                android.widget.Toast.makeText(context, "Playback timestamp is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                showControls = true
                                isAutoHideTransition = false
                                controlsTimeoutKey++
                                PlayerPlaybackPlugin.seekBy(exoPlayer, -10000L)
                                accumulatedSeekSeconds = if (doubleTapSide == "LEFT") accumulatedSeekSeconds + 10 else 10
                                doubleTapSide = "LEFT"
                                doubleTapTriggerKey++
                                val curKey = doubleTapTriggerKey
                                scope.launch {
                                    delay(1200)
                                    if (doubleTapTriggerKey == curKey) {
                                        doubleTapSide = null
                                        accumulatedSeekSeconds = 0
                                        controlsTimeoutKey++
                                    }
                                }
                            }
                        },
                        onTogglePlayPause = {
                            showControls = true
                            isAutoHideTransition = false
                            controlsTimeoutKey++
                            PlayerPlaybackPlugin.togglePlayPause(exoPlayer, context)
                        },
                        onSeekForward10 = {
                            if (isPartyGuest) {
                                android.widget.Toast.makeText(context, "Playback timestamp is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                showControls = true
                                isAutoHideTransition = false
                                controlsTimeoutKey++
                                PlayerPlaybackPlugin.seekBy(exoPlayer, 10000L)
                                accumulatedSeekSeconds = if (doubleTapSide == "RIGHT") accumulatedSeekSeconds + 10 else 10
                                doubleTapSide = "RIGHT"
                                doubleTapTriggerKey++
                                val curKey = doubleTapTriggerKey
                                scope.launch {
                                    delay(1200)
                                    if (doubleTapTriggerKey == curKey) {
                                        doubleTapSide = null
                                        accumulatedSeekSeconds = 0
                                        controlsTimeoutKey++
                                    }
                                }
                            }
                        },
                        onNextEpisode = {
                            if (isPartyGuest) {
                                android.widget.Toast.makeText(context, "Only the party host can change episodes", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                showControls = true
                                isAutoHideTransition = false
                                controlsTimeoutKey++
                                onNextEpisode()
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .scale(playerCustomization.placement.centerScale)
                            .offset(y = playerCustomization.placement.centerOffsetY.dp)
                    )

                    if (false) {
                    // 3. Center Controls — Mobile shows Prev | Play/Pause | Next (double-tap handles seek); Tablet/TV keeps +/-10s
                    AnimatedVisibility(
                        visible = (showControls || isSkipActive) && !isScreenLocked && !isInPip,
                        enter = scaleIn(
                            initialScale = 0.88f,
                            animationSpec = tween(170, easing = FastOutSlowInEasing)
                        ) + fadeIn(tween(130, easing = LinearEasing)),
                        exit = if (isAutoHideTransition) {
                            scaleOut(
                                targetScale = 0.92f,
                                animationSpec = tween(160, easing = FastOutLinearInEasing)
                            ) + fadeOut(tween(200, easing = LinearEasing))
                        } else {
                            fadeOut(tween(110, easing = LinearEasing))
                        },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .scale(playerCustomization.placement.centerScale)
                            .offset(y = playerCustomization.placement.centerOffsetY.dp)
                    ) {
                        val centerLayout = playerCustomization.placement.centerLayout
                        val showMobileSeekButtons = (deviceProfile.isTablet || deviceProfile.isTv) && (!isEffectiveLive || isExoSeekable)
                        val heroSize = when {
                            deviceProfile.isTablet || deviceProfile.isTv -> 62.dp
                            isFullscreen -> 56.dp
                            else -> 48.dp
                        }
                        val epBtnSize = when {
                            deviceProfile.isTablet || deviceProfile.isTv -> 42.dp
                            isFullscreen -> 38.dp
                            else -> 34.dp
                        }
                        val seekBtnSize = 46.dp
                        val buttonSpacing = when {
                            deviceProfile.isTablet || deviceProfile.isTv -> 18.dp
                            isFullscreen -> 20.dp
                            else -> 16.dp
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(buttonSpacing)
                        ) {
                            if (!isTrailerMode && !isMovie && !isEffectiveLive && centerLayout != CenterControlsLayout.PLAY_ONLY) {
                                CxIconButton(
                                    onClick = {
                                        if (isPartyGuest) {
                                            android.widget.Toast.makeText(context, "Only the party host can change episodes", android.widget.Toast.LENGTH_SHORT).show()
                                            return@CxIconButton
                                        }
                                        showControls = true
                                        isAutoHideTransition = false
                                        controlsTimeoutKey++
                                        onPreviousEpisode()
                                    },
                                    enabled = hasPreviousEpisode && !isPartyGuest,
                                    size = epBtnSize,
                                    modifier = Modifier
                                        .offset { IntOffset((playerCustomization.hudLayout.prevEpDeltaX * 800f).roundToInt(), (playerCustomization.hudLayout.prevEpDeltaY * 400f).roundToInt()) }
                                        .scale(playerCustomization.hudLayout.prevEpScale)
                                        .zenkaiFocus(CircleShape)
                                ) {
                                    Icon(
                                        imageVector = playerCustomization.themePack.prevIcon,
                                        contentDescription = "Previous Episode",
                                        tint = Color(0xE6FFFFFF).copy(alpha = if (isPartyGuest) 0.4f else 1f),
                                        modifier = Modifier.size(if (deviceProfile.isTablet || deviceProfile.isTv) 22.dp else 18.dp)
                                    )
                                }
                            }

                            if (showMobileSeekButtons && centerLayout != CenterControlsLayout.PLAY_ONLY) {
                                CxIconButton(
                                    onClick = {
                                        if (isPartyGuest) {
                                            android.widget.Toast.makeText(context, "Playback timestamp is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                            return@CxIconButton
                                        }
                                        showControls = true
                                        isAutoHideTransition = false
                                        controlsTimeoutKey++
                                        PlayerPlaybackPlugin.seekBy(exoPlayer, -10000L)
                                        accumulatedSeekSeconds = if (doubleTapSide == "LEFT") accumulatedSeekSeconds + 10 else 10
                                        doubleTapSide = "LEFT"
                                        doubleTapTriggerKey++
                                        val curKey = doubleTapTriggerKey
                                        scope.launch {
                                            delay(1200)
                                            if (doubleTapTriggerKey == curKey) {
                                                doubleTapSide = null
                                                accumulatedSeekSeconds = 0
                                                controlsTimeoutKey++
                                            }
                                        }
                                    },
                                    size = seekBtnSize,
                                    modifier = Modifier
                                        .offset { IntOffset((playerCustomization.hudLayout.rewindDeltaX * 800f).roundToInt(), (playerCustomization.hudLayout.rewindDeltaY * 400f).roundToInt()) }
                                        .scale(playerCustomization.hudLayout.rewindScale)
                                        .zenkaiFocus(CircleShape)
                                ) {
                                    CxSeekIcon(
                                        isForward = false,
                                        modifier = Modifier.size(26.dp),
                                        tint = Color(0xE6FFFFFF).copy(alpha = if (isPartyGuest) 0.4f else 1f),
                                        fontSize = 9.5.sp
                                    )
                                }
                            }

                            CxIconButton(
                                onClick = {
                                    showControls = true
                                    isAutoHideTransition = false
                                    controlsTimeoutKey++
                                    PlayerPlaybackPlugin.togglePlayPause(exoPlayer, context)
                                },
                                isHero = true,
                                size = heroSize,
                                modifier = Modifier
                                    .offset { IntOffset((playerCustomization.hudLayout.playPauseDeltaX * 800f).roundToInt(), (playerCustomization.hudLayout.playPauseDeltaY * 400f).roundToInt()) }
                                    .scale(playerCustomization.hudLayout.playPauseScale)
                                    .zenkaiFocus(CircleShape)
                            ) {
                                AnimatedContent(
                                    targetState = isPlaying,
                                    transitionSpec = {
                                        (fadeIn(animationSpec = tween(140)) + scaleIn(initialScale = 0.8f, animationSpec = tween(140)))
                                            .togetherWith(fadeOut(animationSpec = tween(100)) + scaleOut(targetScale = 0.8f, animationSpec = tween(100)))
                                    },
                                    label = "heroPlayPauseMorph"
                                ) { playing ->
                                    CxPlayPause(
                                        isPlaying = playing,
                                        modifier = Modifier.size(if (deviceProfile.isTablet || deviceProfile.isTv) 28.dp else if (isFullscreen) 25.dp else 22.dp),
                                        tint = Color.White
                                    )
                                }
                            }

                            if (showMobileSeekButtons && centerLayout != CenterControlsLayout.PLAY_ONLY) {
                                CxIconButton(
                                    onClick = {
                                        if (isPartyGuest) {
                                            android.widget.Toast.makeText(context, "Playback timestamp is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                            return@CxIconButton
                                        }
                                        showControls = true
                                        isAutoHideTransition = false
                                        controlsTimeoutKey++
                                        PlayerPlaybackPlugin.seekBy(exoPlayer, 10000L)
                                        accumulatedSeekSeconds = if (doubleTapSide == "RIGHT") accumulatedSeekSeconds + 10 else 10
                                        doubleTapSide = "RIGHT"
                                        doubleTapTriggerKey++
                                        val curKey = doubleTapTriggerKey
                                        scope.launch {
                                            delay(1200)
                                            if (doubleTapTriggerKey == curKey) {
                                                doubleTapSide = null
                                                accumulatedSeekSeconds = 0
                                                controlsTimeoutKey++
                                            }
                                        }
                                    },
                                    size = seekBtnSize,
                                    modifier = Modifier
                                        .offset { IntOffset((playerCustomization.hudLayout.forwardDeltaX * 800f).roundToInt(), (playerCustomization.hudLayout.forwardDeltaY * 400f).roundToInt()) }
                                        .scale(playerCustomization.hudLayout.forwardScale)
                                        .zenkaiFocus(CircleShape)
                                ) {
                                    CxSeekIcon(
                                        isForward = true,
                                        modifier = Modifier.size(26.dp),
                                        tint = Color(0xE6FFFFFF).copy(alpha = if (isPartyGuest) 0.4f else 1f),
                                        fontSize = 9.5.sp
                                    )
                                }
                            }

                            if (!isTrailerMode && !isMovie && !isEffectiveLive && centerLayout != CenterControlsLayout.PLAY_ONLY) {
                                CxIconButton(
                                    onClick = {
                                        if (isPartyGuest) {
                                            android.widget.Toast.makeText(context, "Only the party host can change episodes", android.widget.Toast.LENGTH_SHORT).show()
                                            return@CxIconButton
                                        }
                                        showControls = true
                                        isAutoHideTransition = false
                                        controlsTimeoutKey++
                                        onNextEpisode()
                                    },
                                    enabled = hasNextEpisode && !isPartyGuest,
                                    size = epBtnSize,
                                    modifier = Modifier
                                        .offset { IntOffset((playerCustomization.hudLayout.nextEpDeltaX * 800f).roundToInt(), (playerCustomization.hudLayout.nextEpDeltaY * 400f).roundToInt()) }
                                        .scale(playerCustomization.hudLayout.nextEpScale)
                                        .zenkaiFocus(CircleShape)
                                ) {
                                    Icon(
                                        imageVector = playerCustomization.themePack.nextIcon,
                                        contentDescription = "Next Episode",
                                        tint = Color(0xE6FFFFFF).copy(alpha = if (isPartyGuest) 0.4f else 1f),
                                        modifier = Modifier.size(if (deviceProfile.isTablet || deviceProfile.isTv) 22.dp else 18.dp)
                                    )
                                }
                            }
                        }
                    }
                    }

                    // 4. Mochy Bottom Bar
                    CineMochyBottomBar(
                        visible = showControls && !isScreenLocked && !isInPip,
                        isScreenLocked = isScreenLocked,
                        showUnlockPrompt = showUnlockPrompt,
                        isAutoHideTransition = isAutoHideTransition,
                        isFullscreen = isFullscreen,
                        isEffectiveLive = isEffectiveLive,
                        isExoSeekable = isExoSeekable,
                        isTrailerMode = isTrailerMode,
                        isPartyGuest = isPartyGuest,
                        currentPositionMs = currentPositionMs,
                        durationMs = durationMs,
                        bufferedPositionMs = bufferedPositionMs,
                        isScrubbing = isScrubbing,
                        scrubPositionMs = scrubPositionMs,
                        showTimeRemaining = showTimeRemaining,
                        playbackSpeed = playbackSpeed,
                        serverName = serverName,
                        isCcOrAudioActive = (isCaptionsEnabled && (activeCuesText != null || activeLoadedSubtitleUrl != null || subtitleTracks.any { it.isSelected })) ||
                            audioTracks.any { it.isSelected } || isDub,
                        isResizeActive = resizeMode != AspectRatioFrameLayout.RESIZE_MODE_FIT,
                        hasQualityTracks = qualityTracks.isNotEmpty() || externalQualityTracks.isNotEmpty(),
                        isQualityManual = (preferredQualityHeight > 0 && externalQualityTracks.isEmpty()) ||
                            userSelectedHlsInStream > 0 ||
                            (externalQualityTracks.isNotEmpty() && !isAutoQuality),
                        liveBehindMs = liveBehindMs,
                        skipMarkerRanges = remember(skipIntervals) { skipIntervals.map { it.startTimeMs to it.endTimeMs } },
                        onToggleTimeRemaining = { showTimeRemaining = !showTimeRemaining },
                        onScrubChange = { frac ->
                            if (isPartyGuest) {
                                android.widget.Toast.makeText(context, "Playback scrub is controlled by the party host", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                val effDur = durationMs.takeIf { it > 0L }
                                    ?: exoPlayer?.duration?.takeIf { it != C.TIME_UNSET && it > 0L }
                                    ?: 0L
                                if (effDur > 0L) {
                                    controlsTimeoutKey++
                                    isScrubbing = true
                                    val newScrubMs = (frac * effDur).toLong().coerceIn(0L, effDur)
                                    scrubPositionMs = newScrubMs
                                    if (isCaptionsEnabled && activeLoadedCues.isNotEmpty()) {
                                        val pos = (newScrubMs - subSyncMs).coerceAtLeast(0L)
                                        val activeCues = findActiveCuesAt(activeLoadedCues, pos)
                                        activeCuesText = if (activeCues.isNotEmpty()) activeCues.map { it.text }.distinct().joinToString("\n") else null
                                    }
                                }
                            }
                        },
                        onScrubFinish = {
                            if (isPartyGuest) {
                                isScrubbing = false
                            } else {
                                isScrubbing = false
                                val p = exoPlayer
                                if (p != null && p.playbackState == Player.STATE_READY && !p.isCurrentMediaItemSeekable) {
                                    if (!hasShownUnseekableHint) {
                                        hasShownUnseekableHint = true
                                        android.widget.Toast.makeText(
                                            context,
                                            "This mirror doesn't support seeking — switch mirror in Quality or Server",
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    }
                                    controlsTimeoutKey++
                                } else {
                                    currentPositionMs = scrubPositionMs
                                    PlayerPlaybackPlugin.seekTo(p, scrubPositionMs)
                                    controlsTimeoutKey++
                                    if (isCaptionsEnabled && activeLoadedCues.isNotEmpty()) {
                                        val pos = (scrubPositionMs - subSyncMs).coerceAtLeast(0L)
                                        val activeCues = findActiveCuesAt(activeLoadedCues, pos)
                                        activeCuesText = if (activeCues.isNotEmpty()) activeCues.map { it.text }.distinct().joinToString("\n") else null
                                    }
                                }
                            }
                        },
                        onSeekToLiveEdge = {
                            controlsTimeoutKey++
                            exoPlayer?.seekToDefaultPosition()
                        },
                        onSuperSkip85s = {
                            exoPlayer?.let { p ->
                                val target = (p.currentPosition + 85_000L).coerceAtMost(durationMs.coerceAtLeast(0L))
                                p.seekTo(target)
                            }
                        },
                        onLockScreen = {
                            com.nyyrox.aniverse.util.AppHaptics.tick(context)
                            isScreenLocked = true
                            showControls = false
                            showUnlockPrompt = true
                            unlockPromptTimerKey++
                        },
                        onUnlockScreen = {
                            com.nyyrox.aniverse.util.AppHaptics.tick(context)
                            isScreenLocked = false
                            showUnlockPrompt = false
                            showControls = true
                            isAutoHideTransition = false
                            controlsTimeoutKey++
                        },
                        onOpenSpeedOrCycle = {
                            showControls = true
                            controlsTimeoutKey++
                            activeSettingsTab = PlayerSettingsTab.SPEED
                            showPlayerSettingsModal = true
                        },
                        onOpenCcAudioSheet = {
                            showControls = true
                            controlsTimeoutKey++
                            showCcAudioSheet = true
                        },
                        onOpenServerSheet = {
                            showControls = true
                            controlsTimeoutKey++
                            activeSettingsTab = PlayerSettingsTab.SERVER
                            showPlayerSettingsModal = true
                        },
                        onCycleAspectRatio = {
                            showControls = true
                            controlsTimeoutKey++
                            val nextMode = when (resizeMode) {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                            notifyFitChange(nextMode)
                        },
                        onOpenQualitySheet = {
                            showControls = true
                            controlsTimeoutKey++
                            activeSettingsTab = PlayerSettingsTab.QUALITY
                            showPlayerSettingsModal = true
                        },
                        onToggleFullscreen = {
                            showControls = true
                            controlsTimeoutKey++
                            onToggleFullscreen()
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset { IntOffset(0, (playerCustomization.hudLayout.seekbarDeltaY * 400f).roundToInt()) }
                            .scale(playerCustomization.hudLayout.seekbarScale)
                    )

                    if (false) {
                    // 4. Bottom Bar — Compact VLC-style: Seekbar + Single Action Row (Lock, CC&Audio, Server*, Aspect, Quality*, Fullscreen)
                    AnimatedVisibility(
                        visible = showControls && !isScreenLocked && !isInPip,
                        enter = slideInVertically(
                            animationSpec = tween(180, easing = FastOutSlowInEasing),
                            initialOffsetY = { it / 2 }
                        ) + fadeIn(tween(140, easing = LinearEasing)),
                        exit = if (isAutoHideTransition) {
                            slideOutVertically(
                                animationSpec = tween(220, easing = FastOutLinearInEasing),
                                targetOffsetY = { it / 3 }
                            ) + fadeOut(tween(240, easing = LinearEasing))
                        } else {
                            fadeOut(tween(130, easing = LinearEasing))
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier)
                            .offset { IntOffset(0, (playerCustomization.hudLayout.seekbarDeltaY * 400f).roundToInt()) }
                            .scale(playerCustomization.hudLayout.seekbarScale)
                    ) {
                        val bottomHPad = when {
                            isFullscreen -> 18.dp
                            glassCompact -> 10.dp
                            else -> 16.dp
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { bottomBarHeightPx = it.height }
                                .padding(
                                    start = bottomHPad,
                                    end = bottomHPad,
                                    top = 2.dp,
                                    bottom = if (isFullscreen) 10.dp else 6.dp
                                )
                        ) {
                            val timeTextAlpha by animateFloatAsState(
                                targetValue = if (showControls && !isAutoHideTransition) 1f else if (showControls) 0.5f else 0f,
                                animationSpec = tween(if (isAutoHideTransition) 180 else 100),
                                label = "timeTextAlpha"
                            )
                            val animatedSeekbarHeight by animateFloatAsState(
                                targetValue = if (showControls && !isAutoHideTransition) playerCustomization.placement.seekbarHeightDp else 2.5f,
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                label = "animatedSeekbarHeight"
                            )

                            // Timeline row: Live status bar vs VOD elapsed | seekbar | remaining/total
                            if (isEffectiveLive && (!isExoSeekable || durationMs <= 0L)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(26.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFEF4444))
                                        )
                                        Text(
                                            text = "LIVE",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            letterSpacing = 0.7.sp
                                        )
                                    }
                                    val cueBrand = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand
                                    val cueSecondary = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brandSecondary
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(cueSecondary)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth()
                                                .background(
                                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                                        listOf(cueBrand, cueSecondary)
                                                    )
                                                )
                                        )
                                    }
                                    Text(
                                        text = buildString {
                                            if (props.isHls || streamUrl.contains(".m3u8", ignoreCase = true) || sniffedStream?.isHls == true) {
                                                append("HLS")
                                            } else {
                                                append("STREAM")
                                            }
                                            if (streamPlaybackInfo.height > 0) {
                                                append(" · ${streamPlaybackInfo.height}p")
                                            }
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFE5E7EB)
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = formatTime(if (isScrubbing) scrubPositionMs else currentPositionMs, durationMs >= 3600_000L),
                                        fontSize = 11.5.sp,
                                        color = Color.White.copy(alpha = 0.92f),
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.graphicsLayer { alpha = timeTextAlpha }
                                    )

                                    BoxWithConstraints(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(26.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        val totalWidth = maxWidth
                                        val activePosMs = if (isScrubbing) scrubPositionMs else currentPositionMs
                                        val playedFrac = if (durationMs > 0L) (activePosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                                        val bufferedFrac = if (durationMs > 0L) (bufferedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

                                        CxSeekbar(
                                            style = playerCustomization.seekbarStyle,
                                            palette = themePalette,
                                            accentColor = if (isEffectiveLive) Color(0xFFDC2626) else playerCustomization.accentColor.resolvedColor(),
                                            playedFrac = playedFrac,
                                            bufferedFrac = bufferedFrac,
                                            isScrubbing = isScrubbing,
                                            heightDp = animatedSeekbarHeight,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        if (durationMs > 0L && skipIntervals.isNotEmpty() && !isEffectiveLive) {
                                            skipIntervals.forEach { interval ->
                                                val startFrac = (interval.startTimeMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                                                val endFrac = (interval.endTimeMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                                                val widthFrac = (endFrac - startFrac).coerceAtLeast(0f)
                                                if (widthFrac > 0.005f) {
                                                    val t = interval.skipType.lowercase(Locale.US)
                                                    val isIntro = t == "op" || t == "mixed-op" || t == "intro" || t == "recap"
                                                    Box(
                                                        modifier = Modifier
                                                            .padding(start = totalWidth * startFrac)
                                                            .width(totalWidth * widthFrac)
                                                            .height(playerCustomization.placement.seekbarHeightDp.dp)
                                                            .clip(RoundedCornerShape(1.dp))
                                                            .background(if (isIntro) Color(0x60FFFFFF) else Color(0x35FFFFFF))
                                                    )
                                                }
                                            }
                                        }

                                        if (isScrubbing && durationMs > 0L) {
                                            val bubbleOffset = (totalWidth * playedFrac) - 24.dp
                                            Box(
                                                modifier = Modifier
                                                    .padding(start = bubbleOffset.coerceAtLeast(0.dp))
                                                    .align(Alignment.TopStart)
                                                    .offset(y = (-14).dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0xEB050506))
                                                    .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = formatTime(scrubPositionMs, durationMs >= 3600_000L),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White.copy(alpha = 0.92f)
                                                )
                                            }
                                        }

                                        val noOpHaptics = remember {
                                            object : androidx.compose.ui.hapticfeedback.HapticFeedback {
                                                override fun performHapticFeedback(hapticFeedbackType: androidx.compose.ui.hapticfeedback.HapticFeedbackType) {}
                                            }
                                        }
                                        androidx.compose.runtime.CompositionLocalProvider(
                                            androidx.compose.ui.platform.LocalHapticFeedback provides noOpHaptics
                                        ) {
                                        Slider(
                                            value = playedFrac,
                                            enabled = !isPartyGuest && durationMs > 0L,
                                            onValueChange = { frac ->
                                                if (isPartyGuest) {
                                                    android.widget.Toast.makeText(context, "Playback scrub is controlled by the party host", android.widget.Toast.LENGTH_SHORT).show()
                                                    return@Slider
                                                }
                                                val effDur = durationMs.takeIf { it > 0L }
                                                    ?: exoPlayer?.duration?.takeIf { it != C.TIME_UNSET && it > 0L }
                                                    ?: 0L
                                                if (effDur <= 0L) return@Slider
                                                controlsTimeoutKey++
                                                isScrubbing = true
                                                val newScrubMs = (frac * effDur).toLong().coerceIn(0L, effDur)
                                                scrubPositionMs = newScrubMs
                                                if (isCaptionsEnabled && activeLoadedCues.isNotEmpty()) {
                                                    val pos = (newScrubMs - subSyncMs).coerceAtLeast(0L)
                                                    val activeCues = findActiveCuesAt(activeLoadedCues, pos)
                                                    activeCuesText = if (activeCues.isNotEmpty()) activeCues.map { it.text }.distinct().joinToString("\n") else null
                                                }
                                            },
                                            onValueChangeFinished = {
                                                if (isPartyGuest) {
                                                    isScrubbing = false
                                                    return@Slider
                                                }
                                                isScrubbing = false
                                                val p = exoPlayer
                                                if (p != null && p.playbackState == Player.STATE_READY && !p.isCurrentMediaItemSeekable) {
                                                    if (!hasShownUnseekableHint) {
                                                        hasShownUnseekableHint = true
                                                        android.widget.Toast.makeText(
                                                            context,
                                                            "This mirror doesn't support seeking — switch mirror in Quality or Server",
                                                            android.widget.Toast.LENGTH_LONG
                                                        ).show()
                                                    }
                                                    controlsTimeoutKey++
                                                    return@Slider
                                                }
                                                currentPositionMs = scrubPositionMs
                                                PlayerPlaybackPlugin.seekTo(p, scrubPositionMs)
                                                controlsTimeoutKey++
                                                if (isCaptionsEnabled && activeLoadedCues.isNotEmpty()) {
                                                    val pos = (scrubPositionMs - subSyncMs).coerceAtLeast(0L)
                                                    val activeCues = findActiveCuesAt(activeLoadedCues, pos)
                                                    activeCuesText = if (activeCues.isNotEmpty()) activeCues.map { it.text }.distinct().joinToString("\n") else null
                                                }
                                            },
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.Transparent,
                                                activeTrackColor = Color.Transparent,
                                                inactiveTrackColor = Color.Transparent
                                            ),
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        }
                                        if (isPartyGuest) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clickable(
                                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        android.widget.Toast.makeText(context, "Playback scrub is controlled by the party host", android.widget.Toast.LENGTH_SHORT).show()
                                                    }
                                            )
                                        }
                                    }

                                    if (isEffectiveLive) {
                                        val isAtLiveEdge = liveBehindMs <= 8_000L
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable {
                                                    controlsTimeoutKey++
                                                    exoPlayer?.seekToDefaultPosition()
                                                }
                                                .padding(horizontal = 4.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isAtLiveEdge) Color(0xFFEF4444) else Color(0xFF9CA3AF))
                                            )
                                            Text(
                                                text = if (isAtLiveEdge) "LIVE" else "GO LIVE",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                        }
                                    } else {
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0x55FFFFFF))
                                                    .clickable {
                                                        exoPlayer?.let { p ->
                                                            val target = (p.currentPosition + 85_000L).coerceAtMost(durationMs.coerceAtLeast(0L))
                                                            p.seekTo(target)
                                                        }
                                                    }
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "+85s",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                            Text(
                                                text = if (showTimeRemaining && durationMs > 0L) {
                                                    val rem = (durationMs - (if (isScrubbing) scrubPositionMs else currentPositionMs)).coerceAtLeast(0L)
                                                    "-${formatTime(rem, durationMs >= 3600_000L)}"
                                                } else {
                                                    formatTime(durationMs, durationMs >= 3600_000L)
                                                },
                                                fontSize = 11.5.sp,
                                                color = Color.White.copy(alpha = 0.92f),
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier
                                                    .graphicsLayer { alpha = timeTextAlpha }
                                                    .clickable { showTimeRemaining = !showTimeRemaining }
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(2.dp))

                            // VLC-style Single Compact Action Row
                            val actionBtnSize = if (glassCompact && !isFullscreen) 34.dp else 38.dp
                            val actionIconSize = if (glassCompact && !isFullscreen) 18.dp else 20.dp
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left: Lock + Unified Audio & Subtitles + Server chip (in fullscreen)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CxActionButton(
                                        size = actionBtnSize,
                                        onClick = {
                                            com.nyyrox.aniverse.util.AppHaptics.tick(context)
                                            isScreenLocked = true
                                            showControls = false
                                            showUnlockPrompt = true
                                            unlockPromptTimerKey++
                                        },
                                        modifier = Modifier.zenkaiFocus(CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = playerCustomization.themePack.unlockIcon,
                                            contentDescription = "Lock Screen",
                                            tint = Color.White,
                                            modifier = Modifier.size(actionIconSize)
                                        )
                                    }

                                    if (!isTrailerMode) {
                                        val activeAudioLangCode = audioTracks.firstOrNull { it.isSelected }?.let { tr ->
                                            val raw = tr.language.takeIf { it.isNotBlank() && it != "und" } ?: tr.label
                                            raw.trim().take(2).uppercase()
                                        } ?: if (isDub) "DUB" else ""
                                        val isAudioActive = audioTracks.size > 1 || isDub || externalAudioTracks.isNotEmpty()
                                        CxActionButton(
                                            size = actionBtnSize,
                                            onClick = {
                                                showControls = true
                                                controlsTimeoutKey++
                                                showAudioSheet = true
                                            },
                                            modifier = Modifier.zenkaiFocus(CircleShape)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.GraphicEq,
                                                    contentDescription = "Audio Language",
                                                    tint = if (isAudioActive) playerCustomization.accentColor.resolvedColor() else Color.White,
                                                    modifier = Modifier.size(actionIconSize)
                                                )
                                                if (activeAudioLangCode.isNotBlank()) {
                                                    Text(
                                                        text = activeAudioLangCode,
                                                        color = Color.White,
                                                        fontSize = 7.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier
                                                            .align(Alignment.BottomEnd)
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(Color.Black.copy(alpha = 0.78f))
                                                            .padding(horizontal = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        val isCcActive = isCaptionsEnabled && (activeCuesText != null || activeLoadedSubtitleUrl != null || subtitleTracks.any { it.isSelected })
                                        CxActionButton(
                                            size = actionBtnSize,
                                            onClick = {
                                                showControls = true
                                                controlsTimeoutKey++
                                                showCaptionModal = true
                                            },
                                            modifier = Modifier.zenkaiFocus(CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Subtitles,
                                                contentDescription = "Captions",
                                                tint = if (isCcActive) playerCustomization.accentColor.resolvedColor() else Color.White,
                                                modifier = Modifier.size(actionIconSize)
                                            )
                                        }

                                        if (isFullscreen && serverName.isNotBlank()) {
                                            Row(
                                                modifier = Modifier
                                                    .zenkaiFocus(RoundedCornerShape(8.dp))
                                                    .clickable(
                                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                                        indication = androidx.compose.material3.ripple(bounded = false)
                                                    ) {
                                                        showControls = true
                                                        controlsTimeoutKey++
                                                        activeSettingsTab = PlayerSettingsTab.SERVER
                                                        showPlayerSettingsModal = true
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Dns,
                                                    contentDescription = "Switch Server",
                                                    tint = Color.White.copy(alpha = 0.9f),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = serverName,
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                // Right: Aspect Fit Cycle + Quality (when tracks exist) + Fullscreen
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CxActionButton(
                                        size = actionBtnSize,
                                        onClick = {
                                            showControls = true
                                            controlsTimeoutKey++
                                            val nextMode = when (resizeMode) {
                                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                            }
                                            notifyFitChange(nextMode)
                                        },
                                        modifier = Modifier.zenkaiFocus(CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AspectRatio,
                                            contentDescription = "Aspect Ratio",
                                            tint = if (resizeMode != AspectRatioFrameLayout.RESIZE_MODE_FIT) playerCustomization.accentColor.resolvedColor() else Color.White,
                                            modifier = Modifier.size(actionIconSize)
                                        )
                                    }

                                    if (qualityTracks.isNotEmpty() || externalQualityTracks.isNotEmpty()) {
                                        val isQualityManual = (preferredQualityHeight > 0 && externalQualityTracks.isEmpty()) ||
                                            userSelectedHlsInStream > 0 ||
                                            (externalQualityTracks.isNotEmpty() && !isAutoQuality)
                                        CxActionButton(
                                            size = actionBtnSize,
                                            onClick = {
                                                showControls = true
                                                controlsTimeoutKey++
                                                activeSettingsTab = PlayerSettingsTab.QUALITY
                                                showPlayerSettingsModal = true
                                            },
                                            modifier = Modifier.zenkaiFocus(CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.HighQuality,
                                                contentDescription = "Quality",
                                                tint = if (isQualityManual) playerCustomization.accentColor.resolvedColor() else Color.White,
                                                modifier = Modifier.size(actionIconSize)
                                            )
                                        }
                                    }

                                    CxActionButton(
                                        size = actionBtnSize,
                                        onClick = {
                                            showControls = true
                                            controlsTimeoutKey++
                                            onToggleFullscreen()
                                        },
                                        modifier = Modifier.zenkaiFocus(CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = if (isFullscreen) playerCustomization.themePack.exitFullscreenIcon else playerCustomization.themePack.fullscreenIcon,
                                            contentDescription = if (isFullscreen) "Exit Fullscreen" else "Fullscreen",
                                            tint = Color.White,
                                            modifier = Modifier.size(actionIconSize)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }

                    // YouTube-style bottom border loading line
                    AnimatedVisibility(
                        visible = (isBuffering || (isInitialLoading && !hasStartedPlayback)) && !isInPip,
                        enter = fadeIn(tween(140)),
                        exit = fadeOut(tween(140)),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        YtBottomLoadingBar(accentColor = playerCustomization.accentColor.resolvedColor())
                    }
                }
                }

                    if (animatedSplitWidth > 1.dp && isLiveChatAllowed && !isInPip && !isTrailerMode && partyCtrl != null) {
                        com.nyyrox.aniverse.party.LiveStreamChatPanel(
                            party = partyCtrl,
                            onOpenRoomSheet = onWatchTogetherClick,
                            onClose = { isLiveChatOpen = false },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(animatedSplitWidth)
                                .fillMaxHeight()
                                .padding(top = 6.dp, bottom = 6.dp, end = 6.dp)
                        )
                    }

                    // Mochy Episodes Drawer (thumbnail + title + 25-episode ranges, replaces numbered box grid)
                    CineMochyEpisodesDrawer(
                        visible = showEpisodesOverlay && onSelectEpisode != null && maxEpisode > 1,
                        maxEpisode = maxEpisode,
                        currentEpisode = props.episode,
                        episodes = props.episodeItems,
                        fallbackPosterUrl = props.posterUrl,
                        isFullscreen = isFullscreen,
                        onSelectEpisode = { epNum ->
                            showEpisodesOverlay = false
                            onSelectEpisode?.invoke(epNum)
                        },
                        onDismiss = { showEpisodesOverlay = false },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )

                    if (false) {
                    // Animated Episodes Drawer near Settings
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showEpisodesOverlay && onSelectEpisode != null && maxEpisode > 1,
                        enter = androidx.compose.animation.slideInHorizontally(
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = 0.85f,
                                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                            )
                        ) { it } + androidx.compose.animation.fadeIn(),
                        exit = androidx.compose.animation.slideOutHorizontally { it } + androidx.compose.animation.fadeOut(),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(if (isFullscreen) 280.dp else 220.dp)
                            .padding(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xEB0E0E12))
                                .border(1.dp, Color(0x2AFFFFFF), RoundedCornerShape(18.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Episodes ($maxEpisode)",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close episodes",
                                    tint = Color(0xFFA1A1AA),
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { showEpisodesOverlay = false }
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                                columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(minSize = 54.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(maxEpisode) { idx ->
                                    val epNum = idx + 1
                                    val isCur = epNum == props.episode
                                    Box(
                                        modifier = Modifier
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isCur) Color.White else Color(0xFF1A1A22))
                                            .border(
                                                width = 1.dp,
                                                color = if (isCur) Color.White else Color(0x18FFFFFF),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                showEpisodesOverlay = false
                                                onSelectEpisode?.invoke(epNum)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$epNum",
                                            color = if (isCur) Color.Black else Color.White,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isCur) FontWeight.ExtraBold else FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }

            PlayerEngineMode.IFRAME_FALLBACK -> {
                IframePlayerView(
                    embedUrl = streamUrl,
                    modifier = Modifier.fillMaxSize(),
                    isFullscreen = isFullscreen,
                    onToggleFullscreen = onToggleFullscreen
                )
            }
        }

    }
    }

    // Right-hand frosted slide-in settings drawer matching PlayerScreen (3).kt
    CineMochySettingsDrawer(
        visible = showPlayerSettingsModal,
        player = exoPlayer,
        playbackSpeed = playbackSpeed,
        onSpeedChange = { speed ->
            playbackSpeed = speed
            exoPlayer?.playbackParameters = PlaybackParameters(speed)
        },
        resizeMode = resizeMode,
        onResizeModeChange = { mode ->
            resizeMode = mode
        },
        sleepTimerMinutes = sleepTimerMinutes,
        onSleepTimerChange = { mins ->
            sleepTimerMinutes = mins
            sleepTimerRemainingSec = if (mins > 0) mins * 60 else 0
        },
        isFullscreen = isFullscreen,
        onToggleFullscreen = onToggleFullscreen,
        gestures = playerCustomization.gestures,
        onGesturesChange = { nextGestures ->
            val updated = playerCustomization.copy(gestures = nextGestures)
            playerCustomization = updated
            storageManager.saveCinePlayerCustomization(updated)
        },
        upscaleLevel = upscaleLevel,
        onUpscaleChange = { lvl ->
            upscaleLevel = lvl
            upscalePrefs.edit().putString("level", lvl.id).apply()
        },
        hdrSurfaceEnabled = hdrSurfaceEnabled,
        useHdrSurfaceActive = useHdrSurface,
        onToggleHdrSurface = { checked ->
            hdrSurfaceEnabled = checked
            storageManager.setHdrSurfaceEnabled(checked)
        },
        streamPlaybackInfo = streamPlaybackInfo,
        initialPage = when (activeSettingsTab) {
            PlayerSettingsTab.SPEED -> "Speed"
            PlayerSettingsTab.QUALITY -> "Quality"
            PlayerSettingsTab.SERVER -> "Server"
            else -> ""
        },
        externalQualityTracks = externalQualityTracks,
        isAutoQuality = isAutoQuality,
        onSelectAutoQuality = {
            tempStepDownMaxHeight = 0
            userSelectedHlsInStream = 0
            preferredQualityHeight = 0
            userChangedGlobalQuality = true
            exoPlayer?.let { p ->
                p.trackSelectionParameters = p.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                    .build()
            }
            onSelectAutoQuality?.invoke()
        },
        onSelectQualityTrack = { opt ->
            if (currentPositionMs > 1000L) streamChangeResumeMs = currentPositionMs
            tempStepDownMaxHeight = 0
            userSelectedHlsInStream = 0
            preferredQualityHeight = 0
            userChangedGlobalQuality = true
            exoPlayer?.let { p ->
                p.trackSelectionParameters = p.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                    .build()
            }
            onSelectQualityTrack?.invoke(opt)
        },
        onVideoQualityHeightSelected = { h ->
            tempStepDownMaxHeight = 0
            userSelectedHlsInStream = h.coerceAtLeast(0)
            preferredQualityHeight = h.coerceAtLeast(0)
            userChangedGlobalQuality = true
        },
        availableServers = availableServers,
        currentServerName = serverName,
        onSelectServer = { srv ->
            if (currentPositionMs > 1000L) streamChangeResumeMs = currentPositionMs
            onSelectServer?.invoke(srv)
        },
        onOpenCaptions = { showCaptionModal = true },
        onOpenCaptionStyle = { showCaptionSettingsModal = true },
        onOpenServersAndAudio = { showCcAudioSheet = true },
        onDismiss = {
            showPlayerSettingsModal = false
            activeSettingsTab = PlayerSettingsTab.MAIN
        }
    )

    // Consolidated Playback Settings Modal (kept disabled while CineMochySettingsDrawer is active)
    if (false && showPlayerSettingsModal) {
        PlayerSettingsModal(
            activeTab = activeSettingsTab,
            onTabChange = { tab: PlayerSettingsTab -> activeSettingsTab = tab },
            isTrailerMode = isTrailerMode,
            isLiveMedia = isEffectiveLive,
            onDismiss = {
                showPlayerSettingsModal = false
                activeSettingsTab = PlayerSettingsTab.MAIN
            },
            anchor = morphAnchor,
            onOpenCaptions = {
                showPlayerSettingsModal = false
                activeSettingsTab = PlayerSettingsTab.MAIN
                showCcAudioSheet = true
            },
            currentCustomization = playerCustomization,
            onApplyCustomization = { newSettings ->
                playerCustomization = newSettings
                storageManager.saveCinePlayerCustomization(newSettings)
            },
            qualityTracks = qualityTracks,
            onSelectQuality = { track: QualityTrackInfo ->
                tempStepDownMaxHeight = 0
                userSelectedHlsInStream = track.height.coerceAtLeast(0)
                if (externalQualityTracks.isEmpty()) {
                    preferredQualityHeight = track.height.coerceAtLeast(0)
                    userChangedGlobalQuality = true
                }
                exoPlayer?.let { p ->
                    val builder = p.trackSelectionParameters.buildUpon()
                    if (track.height <= 0 || track.groupIndex < 0) {
                        userSelectedHlsInStream = 0
                        builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                            .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                    } else {
                        val group = p.currentTracks.groups.getOrNull(track.groupIndex)
                        if (group != null && track.trackIndex in 0 until group.length) {
                            builder.setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                                .setOverrideForType(
                                    TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex)
                                )
                        }
                    }
                    p.trackSelectionParameters = builder.build()
                }
            },
            resizeMode = resizeMode,
            onSelectResizeMode = { mode: Int ->
                notifyFitChange(mode)
            },
            playbackSpeed = playbackSpeed,
            onSelectSpeed = { spd: Float ->
                playbackSpeed = spd
                exoPlayer?.playbackParameters = PlaybackParameters(spd)
            },
            audioTracks = audioTracks,
            onSelectAudio = { track: AudioTrackInfo ->
                hasUserSelectedAudioInSession = true
                val chosenLang = if (track.language.isNotBlank() && track.language != "und") track.language else track.label
                preferredAudioLanguage = chosenLang
                try {
                    scope.launch(Dispatchers.IO) {
                        UserPreferences.saveAudioLanguage(context, chosenLang)
                    }
                } catch (_: Exception) {}
                exoPlayer?.let { p ->
                    applyExoAudioTrack(p, track)
                    if (sniffedStream?.isHls != true && hasStartedPlayback && p.currentPosition > 500L) {
                        p.seekTo(p.currentPosition)
                    }
                }
                audioTracks = audioTracks.map {
                    it.copy(isSelected = it.groupIndex == track.groupIndex && it.trackIndex == track.trackIndex)
                }
                onActiveAudioTracksState?.invoke(track, audioTracks.size > 1)
                props.watchPartyController?.localAudioTrack(
                    com.nyyrox.aniverse.party.AudioTrackRef(track.label, track.language)
                )
            },
            autoPlayNextEnabled = autoPlayNextEnabled,
            onToggleAutoPlayNext = { checked: Boolean ->
                autoPlayNextEnabled = checked
                storageManager.setAutoPlayNext(checked)
                onToggleAutoPlayNext(checked)
            },
            nextEpisodePreviewEnabled = nextEpisodePreviewEnabled,
            onToggleNextEpisodePreview = { checked: Boolean ->
                nextEpisodePreviewEnabled = checked
                storageManager.setNextEpisodePreviewEnabled(checked)
                if (checked) isUpNextCanceled = false
            },
            isMovie = isMovie,
            autoSkipIntroOutroEnabled = autoSkipIntroOutroEnabled,
            onToggleAutoSkipIntroOutro = { checked: Boolean ->
                autoSkipIntroOutroEnabled = checked
                storageManager.setAutoSkipIntroOutro(checked)
                onToggleAutoSkipIntroOutro(checked)
            },
            isAutoServer = isAutoServer,
            onToggleAutoServer = { checked: Boolean ->
                isAutoServer = checked
                storageManager.setAutoServerEnabled(checked)
                props.onToggleAutoServer?.invoke(checked)
            },
            availableServers = availableServers,
            currentStreamUrl = streamUrl,
            onSelectServer = { srv ->
                if (isPartyGuest) {
                    android.widget.Toast.makeText(context, "Server is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    isAutoServer = false
                    storageManager.setAutoServerEnabled(false)
                    props.onToggleAutoServer?.invoke(false)
                    onSelectServer?.invoke(srv)
                }
            },
            serverName = serverName,
            isDub = isDub,
            hasDubAvailable = hasDubAvailable,
            onSwitchAudioStream = { targetDub ->
                if (isPartyGuest) {
                    android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    onSwitchAudioStream?.invoke(targetDub)
                }
            },
            isPartyGuest = isPartyGuest,
            externalAudioTracks = externalAudioTracks,
            onSelectAudioTrack = { opt ->
                if (isPartyGuest) {
                    android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    if (currentPositionMs > 1000L) streamChangeResumeMs = currentPositionMs
                    onSelectAudioTrack?.invoke(opt)
                }
            },
            externalQualityTracks = externalQualityTracks,
            isAutoQuality = isAutoQuality,
            userSelectedHlsHeight = if (externalQualityTracks.isEmpty()) maxOf(userSelectedHlsInStream, preferredQualityHeight) else userSelectedHlsInStream,
            onSelectAutoQuality = {
                tempStepDownMaxHeight = 0
                userSelectedHlsInStream = 0
                preferredQualityHeight = 0
                userChangedGlobalQuality = true
                exoPlayer?.let { p ->
                    p.trackSelectionParameters = p.trackSelectionParameters
                        .buildUpon()
                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                        .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                        .build()
                }
                onSelectAutoQuality?.invoke()
            },
            onSelectQualityTrack = { opt ->
                if (currentPositionMs > 1000L) streamChangeResumeMs = currentPositionMs
                tempStepDownMaxHeight = 0
                userSelectedHlsInStream = 0
                preferredQualityHeight = 0
                userChangedGlobalQuality = true
                exoPlayer?.let { p ->
                    p.trackSelectionParameters = p.trackSelectionParameters
                        .buildUpon()
                        .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                        .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                        .build()
                }
                onSelectQualityTrack?.invoke(opt)
            },
            videoFilters = videoFilters,
            onVideoFiltersChange = { newFilters ->
                videoFilters = newFilters
                storageManager.saveVideoFilters(newFilters)
            },
            upscaleLevel = upscaleLevel,
            onUpscaleChange = { upscaleLevel = it; upscalePrefs.edit().putString("level", it.id).apply() },
            castSummary = when {
                castState.isConnected -> "Connected: ${castState.deviceName ?: "TV"}"
                else -> StreamProxyServer.lanBaseUrl() ?: "Chromecast & LAN Bridge"
            },
            onOpenCast = {
                showPlayerSettingsModal = false
                activeSettingsTab = PlayerSettingsTab.MAIN
                showCastSheet = true
            },
            preferBestQuality = preferBestQualityState,
            onTogglePreferBestQuality = { checked ->
                preferBestQualityState = checked
                storageManager.setPreferBestQuality(checked)
                props.onTogglePreferBestQuality?.invoke(checked)
            },
            hdrSurfaceEnabled = hdrSurfaceEnabled,
            onToggleHdrSurface = { checked ->
                hdrSurfaceEnabled = checked
                storageManager.setHdrSurfaceEnabled(checked)
            },
            useHdrSurfaceActive = useHdrSurface,
            streamPlaybackInfo = streamPlaybackInfo,
            streamSpecLabel = props.streamSpecLabel,
            onSearchMatchClick = props.onSearchMatchClick,
            initialSearchQuery = title,
            onSearchSource = props.onSearchSource,
            onPickSearchMatch = props.onPickSearchMatch,
            sleepTimerMinutes = sleepTimerMinutes,
            sleepTimerRemainingSec = sleepTimerRemainingSec,
            decoderMode = decoderMode,
            onSelectDecoderMode = { newMode ->
                if (newMode != decoderMode) {
                    val curPos = exoPlayer?.currentPosition ?: currentPositionMs
                    if (curPos > 1000L) streamChangeResumeMs = curPos
                    decoderMode = newMode
                    storageManager.setPlayerDecoderMode(newMode)
                }
            },
            onSelectSleepTimer = { mins ->
                sleepTimerMinutes = mins
                sleepTimerRemainingSec = if (mins > 0) mins * 60 else 0
            },
            onEnterPip = {
                showPlayerSettingsModal = false
                activeSettingsTab = PlayerSettingsTab.MAIN
                (context as? ComponentActivity)?.let { act -> MainActivity.enterPip(act) }
            }
        )
    }

    if (showCastSheet) {
        com.nyyrox.aniverse.ui.components.CastAndProxySheet(
            onDismiss = { showCastSheet = false },
            currentMedia = currentCastRequestBase?.copy(positionMs = currentPositionMs),
            onCastStartedPauseLocal = {
                exoPlayer?.let { p ->
                    if (p.playWhenReady || p.isPlaying) p.pause()
                }
            }
        )
    }

    // Subtitle Search & Retrieval logic
    LaunchedEffect(selectedSubSeason, selectedSubEpisode, showCaptionModal, showCcAudioSheet) {
        if (showCaptionModal || showCcAudioSheet) {
            isSearchingCaptions = true
            captionSearchMessage = null
            try {
                val queryTitle = captionSearchQuery.ifBlank { title }
                val directSubs = try {
                    val isCustomQuery = captionSearchQuery.isNotBlank() && !captionSearchQuery.trim().equals(title.trim(), ignoreCase = true)
                    SubtitleRepository.fetchAllSubtitles(
                        anilistId = if (isCustomQuery) 0 else anilistId,
                        title = queryTitle,
                        episode = selectedSubEpisode,
                        season = selectedSubSeason,
                        isMovie = isMovie,
                        audio = if (isDub) "dub" else "sub",
                        activeServerName = serverName,
                        tmdbId = if (isCustomQuery) 0 else tmdbId,
                        imdbId = if (isCustomQuery) null else imdbId
                    )
                } catch (_: Exception) {
                    emptyList()
                }
                val searchSubs = if (directSubs.isEmpty()) {
                    try {
                        SubtitleRepository.searchSubtitlesByTitle(
                            title = queryTitle,
                            season = selectedSubSeason,
                            episode = selectedSubEpisode
                        )
                    } catch (_: Exception) {
                        emptyList()
                    }
                } else emptyList()

                searchedSubtitles = (directSubs + searchSubs).distinctBy { it.url }
                captionSearchMessage = if (searchedSubtitles.isNotEmpty()) {
                    "Found ${searchedSubtitles.size} captions for S${selectedSubSeason}:E${selectedSubEpisode}"
                } else {
                    "No subtitles found for S${selectedSubSeason}:E${selectedSubEpisode}"
                }
            } catch (_: Exception) {
                searchedSubtitles = emptyList()
                captionSearchMessage = "Unable to fetch subtitles"
            } finally {
                isSearchingCaptions = false
            }
        }
    }

    val availableExternal = remember(externalSubtitles, searchedSubtitles, subtitleTracks, selectedSubSeason, selectedSubEpisode, season, episode, serverName) {
        val base = if (selectedSubEpisode == episode && selectedSubSeason == season) {
            (externalSubtitles + searchedSubtitles).distinctBy { it.url }
        } else {
            searchedSubtitles
        }
        val embeddedAsTracks = if (selectedSubEpisode == episode && selectedSubSeason == season) {
            subtitleTracks.map { st ->
                SubtitleTrack(
                    id = "embedded_${st.groupIndex}_${st.trackIndex}",
                    label = st.label,
                    language = st.language,
                    url = "embedded://${st.groupIndex}/${st.trackIndex}",
                    isDefault = st.isSelected,
                    source = "Embedded"
                )
            }
        } else emptyList()
        val srvLow = serverName.lowercase(Locale.US)
        (base + embeddedAsTracks).distinctBy { it.url }.sortedBy { tr ->
            val srcLow = tr.source.lowercase(Locale.US)
            when {
                srvLow.isNotBlank() && srcLow.contains(srvLow) -> 0
                srcLow == "downloaded" -> 0
                srcLow != "opensubtitles" && srcLow != "embedded" -> 1
                srcLow == "embedded" -> 2
                else -> 3
            }
        }
    }

    val handleSelectSubtitleTrack: (SubtitleTrack) -> Unit = handle@{ sub ->
        lastSelectedSubId = sub.id
        preferredSubLabel = sub.label
        preferredSubSource = sub.source
        if (sub.language.isNotBlank()) preferredSubLanguage = sub.language
        if (sub.url.startsWith("embedded://")) {
            val parts = sub.url.removePrefix("embedded://").split("/")
            val gIdx = parts.getOrNull(0)?.toIntOrNull()
            val tIdx = parts.getOrNull(1)?.toIntOrNull()
            val p = exoPlayer
            val grp = if (p != null && gIdx != null) p.currentTracks.groups.getOrNull(gIdx) else null
            if (p != null && grp != null && tIdx != null) {
                activeLoadedCues = emptyList()
                activeCuesText = null
                activeLoadedSubtitleUrl = sub.url
                isCaptionsEnabled = true
                activeCaptionTitle = sub.label
                captionPlayStatus = CaptionPlayStatus.PLAYING
                captionErrorText = null
                downloadingSubtitleId = null
                preferredSubLanguage = sub.language
                p.trackSelectionParameters = p.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setOverrideForType(TrackSelectionOverride(grp.mediaTrackGroup, tIdx))
                    .build()
            }
            return@handle
        }
        exoPlayer?.let { p ->
            p.trackSelectionParameters = p.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        }
        val previousTitle = activeCaptionTitle
        val previousUrl = activeLoadedSubtitleUrl
        captionPlayStatus = CaptionPlayStatus.DOWNLOADING
        downloadingSubtitleId = sub.id
        captionErrorText = null
        preferredSubLanguage = sub.language
        scope.launch {
            try {
                val dlResult = SubtitleRepository.downloadSubtitleFile(context, sub)
                dlResult.onSuccess { file ->
                    try {
                        val raw = file.readText(Charsets.UTF_8)
                        val cues = SubtitleParser.parse(raw)
                        if (cues.isNotEmpty()) {
                            activeLoadedCues = cues
                            activeLoadedSubtitleUrl = sub.url
                            isCaptionsEnabled = true
                            activeCaptionTitle = sub.label
                            captionPlayStatus = CaptionPlayStatus.PLAYING
                            captionErrorText = null
                            downloadingSubtitleId = null
                            val pos = (currentPositionMs - subSyncMs).coerceAtLeast(0L)
                            val activeCues = findActiveCuesAt(cues, pos)
                            activeCuesText = if (activeCues.isNotEmpty()) activeCues.map { it.text }.distinct().joinToString("\n") else null
                        } else {
                            captionPlayStatus = CaptionPlayStatus.ERROR
                            captionErrorText = "No dialogue cues found in ${sub.label}"
                            activeCaptionTitle = previousTitle
                            activeLoadedSubtitleUrl = previousUrl
                            downloadingSubtitleId = null
                        }
                    } catch (_: Exception) {
                        captionPlayStatus = CaptionPlayStatus.ERROR
                        captionErrorText = "Failed to parse subtitle cues"
                        activeCaptionTitle = previousTitle
                        activeLoadedSubtitleUrl = previousUrl
                        downloadingSubtitleId = null
                    }
                }.onFailure { err ->
                    captionPlayStatus = CaptionPlayStatus.ERROR
                    captionErrorText = err.message ?: "Failed to download subtitle"
                    activeCaptionTitle = previousTitle
                    activeLoadedSubtitleUrl = previousUrl
                    downloadingSubtitleId = null
                }
            } catch (e: Exception) {
                captionPlayStatus = CaptionPlayStatus.ERROR
                captionErrorText = e.message ?: "Failed to download subtitle"
                activeCaptionTitle = previousTitle
                activeLoadedSubtitleUrl = previousUrl
                downloadingSubtitleId = null
            }
        }
    }

    val handleTurnOffCaptions: () -> Unit = {
        isCaptionsEnabled = false
        activeLoadedCues = emptyList()
        activeLoadedSubtitleUrl = null
        activeCuesText = null
        captionPlayStatus = CaptionPlayStatus.OFF
        activeCaptionTitle = "Off"
        exoPlayer?.let { p ->
            p.trackSelectionParameters = p.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        }
    }

    // Dedicated Audio Track & Language Selector Modal
    if (showAudioSheet) {
        CxAudioModal(
            audioTracks = audioTracks,
            externalAudioTracks = externalAudioTracks,
            isDub = isDub,
            hasDubAvailable = hasDubAvailable,
            serverName = serverName,
            onSelectAudio = { track ->
                if (isPartyGuest) {
                    android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    hasUserSelectedAudioInSession = true
                    val chosenLang = if (track.language.isNotBlank() && track.language != "und") track.language else track.label
                    preferredAudioLanguage = chosenLang
                    try {
                        scope.launch(Dispatchers.IO) { UserPreferences.saveAudioLanguage(context, chosenLang) }
                    } catch (_: Exception) {}
                    exoPlayer?.let { p ->
                        applyExoAudioTrack(p, track)
                        if (sniffedStream?.isHls != true && hasStartedPlayback && p.currentPosition > 500L) {
                            p.seekTo((p.currentPosition - 50L).coerceAtLeast(0L))
                        }
                    }
                    audioTracks = audioTracks.map {
                        it.copy(isSelected = it.groupIndex == track.groupIndex && it.trackIndex == track.trackIndex)
                    }
                    onActiveAudioTracksState?.invoke(track, audioTracks.size > 1)
                    props.watchPartyController?.localAudioTrack(
                        com.nyyrox.aniverse.party.AudioTrackRef(track.label, track.language)
                    )
                }
            },
            onSelectAudioTrack = { opt ->
                if (isPartyGuest) {
                    android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    if (currentPositionMs > 1000L) streamChangeResumeMs = currentPositionMs
                    onSelectAudioTrack?.invoke(opt)
                }
            },
            onSwitchAudioStream = if (onSwitchAudioStream != null) { targetDub ->
                if (isPartyGuest) {
                    android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    onSwitchAudioStream.invoke(targetDub)
                }
            } else null,
            onOpenServers = {
                showAudioSheet = false
                activeSettingsTab = PlayerSettingsTab.SERVER
                showPlayerSettingsModal = true
            },
            onDismiss = { showAudioSheet = false }
        )
    }

    // Unified VLC Audio & Subtitles Modal
    if (showCcAudioSheet) {
        VlcAudioSubtitleSheet(
            availableSubtitles = availableExternal,
            serverName = serverName,
            isCaptionsEnabled = isCaptionsEnabled,
            activeCaptionTitle = activeCaptionTitle,
            activeSubtitleUrl = activeLoadedSubtitleUrl,
            downloadingSubtitleId = downloadingSubtitleId,
            playStatus = captionPlayStatus,
            errorText = captionErrorText,
            selectedSubtitleId = lastSelectedSubId,
            subSyncMs = subSyncMs,
            onAdjustSync = { delta -> subSyncMs += delta },
            onResetSync = { subSyncMs = 0L },
            onSelectSubtitle = handleSelectSubtitleTrack,
            onTurnOffCaptions = handleTurnOffCaptions,
            onOpenCaptionSettings = {
                showCcAudioSheet = false
                showCaptionSettingsModal = true
            },
            onOpenDialoguePanel = {
                showCcAudioSheet = false
                showDialoguePanel = true
            },
            onUploadClick = { uploadSubLauncher.launch("*/*") },
            audioTracks = audioTracks,
            onSelectAudio = { track ->
                if (isPartyGuest) {
                    android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    hasUserSelectedAudioInSession = true
                    val chosenLang = if (track.language.isNotBlank() && track.language != "und") track.language else track.label
                    preferredAudioLanguage = chosenLang
                    try {
                        scope.launch(Dispatchers.IO) { UserPreferences.saveAudioLanguage(context, chosenLang) }
                    } catch (_: Exception) {}
                    exoPlayer?.let { p ->
                        applyExoAudioTrack(p, track)
                        if (sniffedStream?.isHls != true && hasStartedPlayback && p.currentPosition > 500L) {
                            p.seekTo(p.currentPosition)
                        }
                    }
                    audioTracks = audioTracks.map {
                        it.copy(isSelected = it.groupIndex == track.groupIndex && it.trackIndex == track.trackIndex)
                    }
                    onActiveAudioTracksState?.invoke(track, audioTracks.size > 1)
                    props.watchPartyController?.localAudioTrack(
                        com.nyyrox.aniverse.party.AudioTrackRef(track.label, track.language)
                    )
                }
            },
            externalAudioTracks = externalAudioTracks,
            onSelectAudioTrack = { opt ->
                if (isPartyGuest) {
                    android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    if (currentPositionMs > 1000L) streamChangeResumeMs = currentPositionMs
                    onSelectAudioTrack?.invoke(opt)
                }
            },
            isDub = isDub,
            hasDubAvailable = hasDubAvailable,
            onSwitchAudioStream = if (onSwitchAudioStream != null) { targetDub ->
                if (isPartyGuest) {
                    android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    onSwitchAudioStream.invoke(targetDub)
                }
            } else null,
            availableServers = availableServers,
            isPartyGuest = isPartyGuest,
            onDismiss = { showCcAudioSheet = false }
        )
    }

    // Modern Subtitles Selector Modal (Image 1)
    if (showCaptionModal) {
        CxSubtitlesModal(
            availableSubtitles = availableExternal,
            serverName = serverName,
            isCaptionsEnabled = isCaptionsEnabled,
            activeCaptionTitle = activeCaptionTitle,
            activeSubtitleUrl = activeLoadedSubtitleUrl,
            downloadingSubtitleId = downloadingSubtitleId,
            playStatus = captionPlayStatus,
            errorText = captionErrorText,
            selectedSubtitleId = lastSelectedSubId,
            onSelectSubtitle = handleSelectSubtitleTrack,
            onTurnOffCaptions = handleTurnOffCaptions,
            onOpenSettings = {
                showCaptionModal = false
                showCaptionSettingsModal = true
            },
            onOpenDialoguePanel = {
                showCaptionModal = false
                showDialoguePanel = true
            },
            onUploadClick = { uploadSubLauncher.launch("*/*") },
            onDismiss = { showCaptionModal = false },
            anchor = morphAnchor
        )
    }

    // Full Subtitle / Caption Settings Modal with Presets & Live Design Preview
    if (showCaptionSettingsModal) {
        CaptionSettingsModal(
            captionConfig = captionConfig,
            onConfigChange = { newCfg -> captionConfig = newCfg },
            isCaptionsEnabled = isCaptionsEnabled,
            onToggleCaptions = { isCaptionsEnabled = it },
            subSyncMs = subSyncMs,
            onAdjustSync = { delta -> subSyncMs += delta },
            onResetSync = { subSyncMs = 0L },
            onDismiss = { showCaptionSettingsModal = false }
        )
    }
    // Real-time Dialogue & Transcript Panel Modal
    if (showDialoguePanel) {
        DialoguePanelModal(
            cues = activeLoadedCues,
            currentPositionMs = currentPositionMs,
            subSyncMs = subSyncMs,
            onSubSyncChange = { newOffset -> subSyncMs = newOffset },
            isFullscreen = isFullscreen,
            onSeekTo = { posMs ->
                PlayerPlaybackPlugin.seekTo(exoPlayer, posMs)
            },
            onClose = { showDialoguePanel = false },
            onUploadClick = { uploadSubLauncher.launch("*/*") },
            translationTargetLangCode = translationTargetLangCode,
            translationTargetLangName = translationTargetLangName,
            onSelectTranslation = { code, name ->
                translationTargetLangCode = code
                translationTargetLangName = name
            },
            isTranslating = isTranslating
        )
    }
}

private fun formatTime(millis: Long, forceHours: Boolean = false): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0 || forceHours) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

@Composable
private fun DialoguePanelModal(
    cues: List<SubtitleCue>,
    currentPositionMs: Long,
    subSyncMs: Long,
    onSubSyncChange: (Long) -> Unit,
    isFullscreen: Boolean,
    onSeekTo: (Long) -> Unit,
    onClose: () -> Unit,
    onUploadClick: () -> Unit,
    translationTargetLangCode: String?,
    translationTargetLangName: String?,
    onSelectTranslation: (code: String?, name: String?) -> Unit,
    isTranslating: Boolean,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val adjustedPos = (currentPositionMs - subSyncMs).coerceAtLeast(0L)
    val activeCueIndex = remember(cues, adjustedPos) {
        findCueIndexAt(cues, adjustedPos)
    }

    // Auto-scroll to keep active cue centered
    LaunchedEffect(activeCueIndex) {
        if (activeCueIndex >= 0 && searchQuery.isBlank() && !listState.isScrollInProgress) {
            val targetScroll = (activeCueIndex - 2).coerceAtLeast(0)
            listState.animateScrollToItem(targetScroll)
        }
    }

    val displayCues = remember(cues, searchQuery) {
        if (searchQuery.isBlank()) {
            cues.mapIndexed { idx, cue -> idx to cue }
        } else {
            cues.mapIndexedNotNull { idx, cue ->
                if (cue.text.contains(searchQuery, ignoreCase = true)) idx to cue else null
            }
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ApplyCineDialogBlurAndInsets(blurRadiusPx = 26)
        val blurActive = rememberCrossWindowBlur()
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = if (isFullscreen) Alignment.CenterEnd else Alignment.Center
        ) {
            Box(
                modifier = modifier
                    .then(
                        if (isFullscreen) {
                            Modifier
                                .displayCutoutPadding()
                                .navigationBarsPadding()
                                .imePadding()
                                .fillMaxHeight()
                                .fillMaxWidth(0.48f)
                                .widthIn(max = 440.dp)
                        } else {
                            Modifier
                                .navigationBarsPadding()
                                .imePadding()
                                .fillMaxWidth(0.95f)
                                .fillMaxHeight(0.88f)
                        }
                    )
                    .cineFrostedSurface(RoundedCornerShape(20.dp), isBlurBehindActive = blurActive)
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.FormatListBulleted,
                                contentDescription = null,
                                tint = OttPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Dialogue Transcript",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "${cues.size} lines",
                                    color = OttTextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Upload button
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x18FFFFFF))
                                    .clickable { onUploadClick() }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.UploadFile,
                                    contentDescription = "Upload",
                                    tint = OttPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Upload",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Close button
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x20FFFFFF))
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    // Search input
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x18FFFFFF))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = "Search",
                                tint = OttTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search dialogue...",
                                        color = OttTextMuted,
                                        fontSize = 12.sp
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = LocalTextStyle.current.copy(
                                        color = Color.White,
                                        fontSize = 12.sp
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = "Clear",
                                    tint = OttTextMuted,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { searchQuery = "" }
                                )
                            }
                        }
                    }

                    // Translation bar in Dialogue panel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Translate:",
                            color = OttSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        val isOff = translationTargetLangCode == null
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isOff) OttPrimary else Color(0x16FFFFFF))
                                .clickable { onSelectTranslation(null, null) }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Off",
                                color = if (isOff) Color.Black else Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TranslationService.SUPPORTED_LANGUAGES.forEach { (name, code) ->
                            val isSel = translationTargetLangCode == code
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSel) Color(0xFF10B981) else Color(0x16FFFFFF))
                                    .clickable { onSelectTranslation(code, name) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = name,
                                    color = if (isSel) Color.Black else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Dialogue cues list
                    if (cues.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "No subtitles loaded yet",
                                    color = OttTextMuted,
                                    fontSize = 12.sp
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(OttPrimary)
                                        .clickable { onUploadClick() }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.UploadFile,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Upload .SRT / .VTT",
                                        color = Color.Black,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else if (displayCues.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No dialogue matches \"$searchQuery\"",
                                color = OttTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                    // Live Timing Sync Bar with +/- Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x18FFFFFF))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val syncSec = subSyncMs / 1000.0
                        val syncText = (if (subSyncMs > 0) "+" else "") + String.format(Locale.US, "%.1fs", syncSec)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Timing Sync:",
                                color = OttSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = syncText,
                                color = if (subSyncMs != 0L) OttPrimary else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0x22FFFFFF))
                                    .zenkaiFocus(shape = RoundedCornerShape(4.dp))
                                    .clickable { onSubSyncChange(subSyncMs - 500L) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("-0.5s", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0x22FFFFFF))
                                    .zenkaiFocus(shape = RoundedCornerShape(4.dp))
                                    .clickable { onSubSyncChange(subSyncMs + 500L) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("+0.5s", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            if (subSyncMs != 0L) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0x22E50914))
                                        .zenkaiFocus(shape = RoundedCornerShape(4.dp))
                                        .clickable { onSubSyncChange(0L) }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Reset", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(displayCues, key = { _, pair -> "${pair.first}_${pair.second.startMs}" }) { _, (originalIndex, cue) ->
                            val isActive = originalIndex == activeCueIndex
                            val cueAccent = com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand
                            val cueOnAccent = com.nyyrox.aniverse.ui.components.contrastOnAccent(cueAccent)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isActive) cueAccent.copy(alpha = 0.20f) else Color(0x10FFFFFF))
                                    .border(
                                        width = if (isActive) 1.5.dp else 0.5.dp,
                                        color = if (isActive) cueAccent else Color(0x16FFFFFF),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        onSeekTo(cue.startMs)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Timestamp pill
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isActive) cueAccent else Color(0x22FFFFFF))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = formatTime(cue.startMs),
                                        color = if (isActive) cueOnAccent else OttTextSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                // Dialogue line (translated if translation active)
                                val dialogueText = if (translationTargetLangCode != null) {
                                    TranslationService.getCached(cue.text, translationTargetLangCode) ?: cue.text
                                } else {
                                    cue.text
                                }
                                Text(
                                    text = dialogueText,
                                    color = if (isActive) Color.White else Color(0xDDFFFFFF),
                                    fontSize = 12.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )

                                // Sync this dialogue line to current video time
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isActive) cueAccent.copy(alpha = 0.25f) else Color(0x18FFFFFF))
                                        .border(0.5.dp, if (isActive) cueAccent else Color(0x25FFFFFF), RoundedCornerShape(6.dp))
                                        .clickable {
                                            val diff = currentPositionMs - cue.startMs
                                            onSubSyncChange(diff)
                                        }
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Sync",
                                            tint = if (isActive) Color.White else OttPrimary,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = "Sync",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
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
        }
    }
}

/**
 * Show synthetic Sub/Dub switcher only for MegaPlay and Vidstream anime servers that expose separate streams.
 */
internal fun shouldShowAnimeSubDubToggle(
    onSwitchAudioStreamPresent: Boolean,
    hasExternalAudioTracks: Boolean,
    serverName: String,
    availableServerIdsAndNames: List<Pair<String, String>> = emptyList()
): Boolean {
    if (!onSwitchAudioStreamPresent || hasExternalAudioTracks) return false
    return serverName.contains("megaplay", ignoreCase = true) ||
        serverName.contains("vidstream", ignoreCase = true) ||
        availableServerIdsAndNames.any { (id, name) ->
            (name.equals(serverName, ignoreCase = true) ||
                id.equals(serverName, ignoreCase = true)) &&
                (id.contains("megaplay", ignoreCase = true) ||
                    id.contains("vidstream", ignoreCase = true))
        }
}

internal fun shouldAutoSwitchQuality(
    hasExternalQualities: Boolean,
    isExternalAutoSelected: Boolean,
    manualHlsHeight: Int
): Boolean = if (hasExternalQualities) {
    isExternalAutoSelected && manualHlsHeight <= 0
} else {
    manualHlsHeight <= 0
}

@Composable
private fun PlayerSettingsModal(
    activeTab: PlayerSettingsTab,
    onTabChange: (PlayerSettingsTab) -> Unit,
    onOpenCaptions: () -> Unit = {},
    anchor: androidx.compose.ui.geometry.Rect? = null,
    onDismiss: () -> Unit,
    onApplyCustomization: (CinePlayerCustomizationSettings) -> Unit = {},
    currentCustomization: CinePlayerCustomizationSettings = CinePlayerCustomizationSettings(),
    qualityTracks: List<QualityTrackInfo>,
    onSelectQuality: (QualityTrackInfo) -> Unit,
    resizeMode: Int,
    onSelectResizeMode: (Int) -> Unit,
    playbackSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    audioTracks: List<AudioTrackInfo>,
    onSelectAudio: (AudioTrackInfo) -> Unit,
    autoPlayNextEnabled: Boolean,
    onToggleAutoPlayNext: (Boolean) -> Unit,
    nextEpisodePreviewEnabled: Boolean = false,
    onToggleNextEpisodePreview: (Boolean) -> Unit = {},
    autoSkipIntroOutroEnabled: Boolean,
    onToggleAutoSkipIntroOutro: (Boolean) -> Unit,
    isMovie: Boolean = false,
    isAutoServer: Boolean = true,
    onToggleAutoServer: (Boolean) -> Unit = {},
    availableServers: List<StreamServerOption> = emptyList(),
    currentStreamUrl: String = "",
    onSelectServer: (StreamServerOption) -> Unit = {},
    serverName: String = "",
    isDub: Boolean = false,
    hasDubAvailable: Boolean = true,
    onSwitchAudioStream: ((Boolean) -> Unit)? = null,
    isPartyGuest: Boolean = false,
    externalAudioTracks: List<CinePlayerAudioOption> = emptyList(),
    onSelectAudioTrack: ((CinePlayerAudioOption) -> Unit)? = null,
    externalQualityTracks: List<CinePlayerQualityOption> = emptyList(),
    onSelectQualityTrack: ((CinePlayerQualityOption) -> Unit)? = null,
    isAutoQuality: Boolean = true,
    onSelectAutoQuality: () -> Unit = {},
    userSelectedHlsHeight: Int = 0,
    videoFilters: VideoFiltersState = VideoFiltersState(),
    onVideoFiltersChange: (VideoFiltersState) -> Unit = {},
    upscaleLevel: UpscaleLevel = UpscaleLevel.OFF,
    onUpscaleChange: (UpscaleLevel) -> Unit = {},
    castSummary: String = "",
    onOpenCast: () -> Unit = {},
    isTrailerMode: Boolean = false,
    isLiveMedia: Boolean = false,
    preferBestQuality: Boolean = true,
    onTogglePreferBestQuality: (Boolean) -> Unit = {},
    hdrSurfaceEnabled: Boolean = true,
    onToggleHdrSurface: (Boolean) -> Unit = {},
    useHdrSurfaceActive: Boolean = true,
    streamPlaybackInfo: StreamPlaybackInfo = StreamPlaybackInfo(),
    streamSpecLabel: String = "",
    onSearchMatchClick: (() -> Unit)? = null,
    initialSearchQuery: String = "",
    onSearchSource: (suspend (String) -> List<com.nyyrox.aniverse.data.movie.MovieManualCandidate>)? = null,
    onPickSearchMatch: ((com.nyyrox.aniverse.data.movie.MovieManualCandidate) -> Unit)? = null,
    sleepTimerMinutes: Int = 0,
    sleepTimerRemainingSec: Int = 0,
    onSelectSleepTimer: (Int) -> Unit = {},
    decoderMode: String = "auto",
    onSelectDecoderMode: (String) -> Unit = {},
    onEnterPip: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val showAnimeSubDubToggle = shouldShowAnimeSubDubToggle(
        onSwitchAudioStreamPresent = onSwitchAudioStream != null,
        hasExternalAudioTracks = externalAudioTracks.isNotEmpty(),
        serverName = serverName,
        availableServerIdsAndNames = availableServers.map { it.serverId to it.serverName }
    )

    PlayerPanel(onDismiss = onDismiss) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            when (activeTab) {
                PlayerSettingsTab.MAIN -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Settings",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(start = 8.dp, top = 2.dp, bottom = 6.dp)
                            )
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Quick actions
                        val sleepTileLabel = when {
                            sleepTimerMinutes == -1 -> "End Ep"
                            sleepTimerMinutes > 0 -> "${(sleepTimerRemainingSec + 59) / 60}m"
                            else -> "Timer"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isTrailerMode) {
                                QuickTile(Icons.Outlined.Speed, "${playbackSpeed}x", { onTabChange(PlayerSettingsTab.SPEED) }, Modifier.weight(1f))
                                QuickTile(Icons.Outlined.HighQuality, "Quality", { onTabChange(PlayerSettingsTab.QUALITY) }, Modifier.weight(1f))
                                QuickTile(Icons.Default.AspectRatio, "Aspect", { onTabChange(PlayerSettingsTab.ORIENTATION) }, Modifier.weight(1f))
                            } else if (isLiveMedia) {
                                QuickTile(Icons.Outlined.Subtitles, "Audio & CC", { onOpenCaptions() }, Modifier.weight(1f))
                                QuickTile(Icons.Outlined.HighQuality, "Quality", { onTabChange(PlayerSettingsTab.QUALITY) }, Modifier.weight(1f))
                                QuickTile(Icons.Default.AspectRatio, "Aspect", { onTabChange(PlayerSettingsTab.ORIENTATION) }, Modifier.weight(1f))
                            } else {
                                QuickTile(Icons.Outlined.Subtitles, "Audio & CC", { onOpenCaptions() }, Modifier.weight(1f))
                                QuickTile(Icons.Outlined.Speed, "${playbackSpeed}x", { onTabChange(PlayerSettingsTab.SPEED) }, Modifier.weight(1f))
                                QuickTile(Icons.Default.History, sleepTileLabel, { onTabChange(PlayerSettingsTab.SLEEP_TIMER) }, Modifier.weight(1f))
                                QuickTile(Icons.Outlined.HighQuality, "Quality", { onTabChange(PlayerSettingsTab.QUALITY) }, Modifier.weight(1f))
                            }
                        }

                        if (!isTrailerMode) {
                            // 1. Server & Audio Track (Always visible in CinePlayer)
                            val serverSubtitle = if (isAutoServer) {
                                if (serverName.isNotBlank()) "Auto ($serverName)" else "Auto (Best)"
                            } else {
                                serverName.ifBlank { "Manual" }
                            }
                            SettingsItemRow(
                                icon = Icons.Default.Dns,
                                title = if (showAnimeSubDubToggle) "Server & Audio" else "Server",
                                subtitle = serverSubtitle,
                                onClick = { onTabChange(PlayerSettingsTab.SERVER) }
                            )
                            SettingsItemRow(
                                icon = Icons.Default.Cast,
                                title = "Cast & Wi-Fi Proxy",
                                subtitle = castSummary.ifBlank { "Chromecast & LAN Bridge" },
                                onClick = onOpenCast
                            )
                            if (onEnterPip != null) {
                                SettingsItemRow(
                                    icon = Icons.Outlined.PictureInPictureAlt,
                                    title = "Picture-in-Picture",
                                    subtitle = "Minimize into floating window",
                                    onClick = onEnterPip
                                )
                            }
                        }

                        // 5. Aspect Ratio / Video Fit
                        val fitSubtitle = when (resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Fill"
                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Stretch"
                            else -> "Fit"
                        }
                        SettingsItemRow(
                            icon = Icons.Default.AspectRatio,
                            title = "Aspect Ratio",
                            subtitle = fitSubtitle,
                            onClick = { onTabChange(PlayerSettingsTab.ORIENTATION) }
                        )

// 7. Visual Enhancements & Shaders
                        val vfxSubtitle = if (!videoFilters.isDefault) {
                            val pName = VIDEO_FILTER_PRESETS.find { it.id == videoFilters.preset }?.label ?: "Custom"
                            pName
                        } else {
                            "Default"
                        }
                        SettingsItemRow(
                            icon = Icons.Default.Tune,
                            title = "Visual Enhancements",
                            subtitle = vfxSubtitle,
                            onClick = { onTabChange(PlayerSettingsTab.PICTURE) }
                        )

                        // 8. Player Gestures
                        val g = currentCustomization.gestures
                        val activeGesturesCount = listOf(
                            g.volumeEnabled,
                            g.brightnessEnabled,
                            g.swipeSeekEnabled,
                            g.holdTo2xEnabled,
                            g.doubleTapSeekEnabled,
                            g.pinchToZoomEnabled
                        ).count { it }
                        val gestureSubtitle = when {
                            !g.masterEnabled || activeGesturesCount == 0 -> "Off"
                            activeGesturesCount == 6 -> "All on"
                            else -> "$activeGesturesCount of 6 on"
                        }
                        SettingsItemRow(
                            icon = Icons.Default.TouchApp,
                            title = "Player Gestures",
                            subtitle = gestureSubtitle,
                            onClick = { onTabChange(PlayerSettingsTab.GESTURES) }
                        )

                        if (!isTrailerMode) {
                            // 9. Player Themes & Colors
                            SettingsItemRow(
                                icon = Icons.Default.DashboardCustomize,
                                title = "Themes",
                                subtitle = currentCustomization.themePack.displayName,
                                onClick = { onTabChange(PlayerSettingsTab.THEME_PACKS) }
                            )

                            if (!isLiveMedia) {
                            // 10. Auto-Play Next
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleAutoPlayNext(!autoPlayNextEnabled) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayCircle,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Auto-Play Next",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (autoPlayNextEnabled) "On" else "Off",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                                CxSwitch(
                                    checked = autoPlayNextEnabled,
                                    onCheckedChange = { onToggleAutoPlayNext(it) }
                                )
                            }

                            if (!isMovie) {
                                // 10b. Next Episode Preview Popup (11s window)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onToggleNextEpisodePreview(!nextEpisodePreviewEnabled) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SkipNext,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "Next Episode Preview",
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = if (nextEpisodePreviewEnabled) "On" else "Off",
                                                color = Color(0xFF94A3B8),
                                                fontSize = 11.5.sp
                                            )
                                        }
                                    }
                                    CxSwitch(
                                        checked = nextEpisodePreviewEnabled,
                                        onCheckedChange = { onToggleNextEpisodePreview(it) }
                                    )
                                }
                            }

                            // 11. Auto-Skip Intro/Outro
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleAutoSkipIntroOutro(!autoSkipIntroOutroEnabled) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FastForward,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Auto-Skip Intro & Outro",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (autoSkipIntroOutroEnabled) "On" else "Off",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                                CxSwitch(
                                    checked = autoSkipIntroOutroEnabled,
                                    onCheckedChange = { onToggleAutoSkipIntroOutro(it) }
                                )
                            }
                            }

                            // 12. Video Information (opens inside exact same Player Settings UI)
                            val quickResLabel = when {
                                streamPlaybackInfo.height >= 2100 || streamPlaybackInfo.width >= 3500 -> "4K UHD"
                                streamPlaybackInfo.height >= 1400 || streamPlaybackInfo.width >= 2400 -> "2K QHD"
                                streamPlaybackInfo.height > 0 -> "${streamPlaybackInfo.height}p"
                                else -> streamSpecLabel.ifBlank { "Live stats" }
                            }
                            val infoRowSummary = listOfNotNull(
                                quickResLabel.takeIf { it.isNotBlank() },
                                streamPlaybackInfo.colorFormat.takeIf { it.isNotBlank() && it != "SDR" },
                                streamPlaybackInfo.videoCodec.takeIf { it.isNotBlank() },
                                streamPlaybackInfo.audioCodec.takeIf { it.isNotBlank() }
                            ).joinToString(" · ").ifBlank { "Codec, HDR, Audio & Container" }
                            val decoderSummary = when (decoderMode.lowercase()) {
                                "hw" -> "Hardware (HW)"
                                "sw" -> "Software (SW)"
                                else -> "System (Auto)"
                            }
                            SettingsItemRow(
                                icon = Icons.Default.Tune,
                                title = "Decoder",
                                subtitle = decoderSummary,
                                onClick = { onTabChange(PlayerSettingsTab.DECODER) }
                            )
                            SettingsItemRow(
                                icon = Icons.Default.Info,
                                title = "Video Information",
                                subtitle = infoRowSummary,
                                onClick = { onTabChange(PlayerSettingsTab.STREAM_INFO) }
                            )
                            if (onSearchSource != null || onSearchMatchClick != null) {
                                SettingsItemRow(
                                    icon = Icons.Default.Search,
                                    title = "Wrong title? Search source",
                                    subtitle = "Search directly on ${serverName.ifBlank { "active source" }}",
                                    onClick = {
                                        if (onSearchSource != null) {
                                            onTabChange(PlayerSettingsTab.SEARCH_MATCH)
                                        } else {
                                            onDismiss()
                                            onSearchMatchClick?.invoke()
                                        }
                                    }
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                    }
                }

                PlayerSettingsTab.QUALITY -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SubHeader(title = "Quality", onBack = { onTabChange(PlayerSettingsTab.MAIN) }, onClose = onDismiss)
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))

                        if (!isTrailerMode) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x14FFFFFF))
                                    .clickable { onTogglePreferBestQuality(!preferBestQuality) }
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "Best Audio & Video (4K/2K · HDR · 5.1)",
                                        color = if (preferBestQuality) OttPrimary else Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (preferBestQuality) "Auto-picks highest res, HDR10/DV & E-AC-3 5.1" else "Balanced 1080p for faster startup",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 11.sp
                                    )
                                }
                                CxSwitch(
                                    checked = preferBestQuality,
                                    onCheckedChange = { onTogglePreferBestQuality(it) }
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                        }

                        if (externalQualityTracks.isNotEmpty()) {
                            // MP4 & external direct stream qualities (switches stream URL)
                            if (qualityTracks.size > 1) {
                                Text(
                                    text = "STREAM SOURCES / MIRRORS",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            val isAutoExternalSelected = isAutoQuality && userSelectedHlsHeight <= 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isAutoExternalSelected) Color(0x1FFFFFFF) else Color.Transparent)
                                    .clickable {
                                        onSelectAutoQuality()
                                        onDismiss()
                                    }
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto",
                                        color = if (isAutoExternalSelected) OttPrimary else Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (isAutoExternalSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0x1AFFFFFF))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "Adaptive",
                                            color = if (isAutoExternalSelected) OttPrimary else Color(0xFFCBD5E1),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (isAutoExternalSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            externalQualityTracks.forEach { track ->
                                val isSelected = !isAutoQuality && track.isSelected
                                val displayTitle = track.label
                                    .replace(Regex("""\s*\([^)]*(?:MB|GB|TB)[^)]*\)\s*$""", RegexOption.IGNORE_CASE), "")
                                    .replace(Regex("""\s*·\s*(?:MP4|MKV|HLS|WEBM)\b""", RegexOption.IGNORE_CASE), "")
                                    .trim()
                                val fmtBadge = track.format.trim().uppercase().takeIf { it.isNotBlank() } ?: "MP4"
                                val storageBadge = track.sizeLabel
                                    ?: track.sizeBytes?.let { com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.formatBytes(it) }
                                    ?: Regex("""\(([^)]*(?:MB|GB|TB))\)""", RegexOption.IGNORE_CASE).find(track.label)?.groupValues?.get(1)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) Color(0x1FFFFFFF) else Color.Transparent)
                                        .clickable {
                                            onSelectQualityTrack?.invoke(track)
                                            onDismiss()
                                        }
                                        .padding(vertical = 10.dp, horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayTitle.ifBlank { track.id },
                                            color = if (isSelected) OttPrimary else Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0x18FFFFFF))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = fmtBadge,
                                                color = if (isSelected) OttPrimary else Color(0xFF94A3B8),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (!storageBadge.isNullOrBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0x1AFFFFFF))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = storageBadge,
                                                    color = if (isSelected) OttPrimary else Color(0xFFCBD5E1),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                        if (isSelected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                            if (qualityTracks.size > 1) {
                                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))
                                Text(
                                    text = "STREAM RESOLUTIONS (HLS)",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                                val isAutoMode = userSelectedHlsHeight <= 0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isAutoMode) Color(0x1FFFFFFF) else Color.Transparent)
                                        .clickable {
                                            onSelectQuality(QualityTrackInfo(-1, -1, 0, 0, "Auto", false))
                                            onDismiss()
                                        }
                                        .padding(vertical = 10.dp, horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Auto (Adaptive)",
                                        color = if (isAutoMode) OttPrimary else Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (isAutoMode) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (isAutoMode) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                                qualityTracks.forEach { track ->
                                    val isSelected = !isAutoMode && userSelectedHlsHeight == track.height
                                    val mbpsLabel = if (track.bitrate > 0) {
                                        String.format(Locale.US, "%.1f Mbps", track.bitrate / 1_000_000.0)
                                    } else null
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isSelected) Color(0x1FFFFFFF) else Color.Transparent)
                                            .clickable {
                                                onSelectQuality(track)
                                                onDismiss()
                                            }
                                            .padding(vertical = 10.dp, horizontal = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = track.label,
                                            color = if (isSelected) OttPrimary else Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (mbpsLabel != null) {
                                                Text(
                                                    text = mbpsLabel,
                                                    color = Color(0xFF94A3B8),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                            if (isSelected) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (qualityTracks.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = "Auto (Native Quality)", color = OttPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                            }
                        } else {
                            val isAutoMode = userSelectedHlsHeight <= 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isAutoMode) Color(0x1FFFFFFF) else Color.Transparent)
                                    .clickable {
                                        onSelectQuality(QualityTrackInfo(-1, -1, 0, 0, "Auto", false))
                                        onDismiss()
                                    }
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Auto (Adaptive)",
                                    color = if (isAutoMode) OttPrimary else Color(0xCCFFFFFF),
                                    fontSize = 14.sp,
                                    fontWeight = if (isAutoMode) FontWeight.Bold else FontWeight.Normal
                                )
                                if (isAutoMode) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                            qualityTracks.forEach { track ->
                                val isSelected = !isAutoMode && userSelectedHlsHeight == track.height
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) Color(0x1FFFFFFF) else Color.Transparent)
                                        .clickable {
                                            onSelectQuality(track)
                                            onDismiss()
                                        }
                                        .padding(vertical = 10.dp, horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = track.label,
                                        color = if (isSelected) OttPrimary else Color(0xCCFFFFFF),
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }

                PlayerSettingsTab.SERVER -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SubHeader(
                            title = if (showAnimeSubDubToggle) "Server & Audio" else "Server",
                            onBack = { onTabChange(PlayerSettingsTab.MAIN) },
                            onClose = onDismiss
                        )
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))

                        // 1. Auto-Select Master Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (isPartyGuest) {
                                        android.widget.Toast.makeText(context, "Server is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                        return@clickable
                                    }
                                    onToggleAutoServer(!isAutoServer)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Auto-Select Best Server",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (isAutoServer) "Auto, lowest latency" else "Manual",
                                        color = if (isAutoServer) Color(0xFFE2E8F0) else Color(0x80FFFFFF),
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                            CxSwitch(
                                checked = isAutoServer,
                                onCheckedChange = { onToggleAutoServer(it) }
                            )
                        }

                        if (showAnimeSubDubToggle) {
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))

                            // 2. Audio Version (Sub / Dub — strictly for MegaPlay & Vidstream anime servers)
                            Text(
                                text = "AUDIO VERSION",
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Sub Button
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (!isDub) Color(0x28FFFFFF) else Color(0x0EFFFFFF))
                                        .clickable {
                                            if (isPartyGuest) {
                                                android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                                return@clickable
                                            }
                                            if (isDub) {
                                                onSwitchAudioStream?.invoke(false)
                                            }
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (!isDub) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(16.dp))
                                        }
                                        Text(
                                            text = "Sub (Japanese)",
                                            color = if (!isDub) OttPrimary else Color(0xCCFFFFFF),
                                            fontSize = 13.sp,
                                            fontWeight = if (!isDub) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }

                                // Dub Button
                                val dubAvailable = hasDubAvailable
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isDub) Color(0x28FFFFFF) else Color(0x0EFFFFFF))
                                        .clickable(enabled = dubAvailable) {
                                            if (isPartyGuest) {
                                                android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                                return@clickable
                                            }
                                            if (!isDub && dubAvailable) {
                                                onSwitchAudioStream?.invoke(true)
                                            }
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isDub) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(16.dp))
                                        }
                                        Text(
                                            text = if (dubAvailable) "Dub (English)" else "Dub (N/A)",
                                            color = when {
                                                !dubAvailable -> Color(0x40FFFFFF)
                                                isDub -> OttPrimary
                                                else -> Color(0xCCFFFFFF)
                                            },
                                            fontSize = 13.sp,
                                            fontWeight = if (isDub) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))

                        // 3. Available Servers List
                        Text(
                            text = "AVAILABLE SERVERS",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )

                        if (isAutoServer) {
                            Text(
                                text = "Auto mode is active. Tap any server to lock manual playback.",
                                color = Color(0xFF64748B),
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }

                        if (availableServers.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = "Default Direct Stream", color = OttPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                            }
                        } else {
                            availableServers.forEach { srv ->
                                val isSelected = if (currentStreamUrl.isNotBlank() && srv.streamUrl == currentStreamUrl) {
                                    true
                                } else if (serverName.isNotBlank()) {
                                    srv.serverName.equals(serverName, ignoreCase = true) ||
                                        serverName.startsWith("${srv.serverName} ·", ignoreCase = true)
                                } else {
                                    false
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) Color(0x1FFFFFFF) else Color.Transparent)
                                        .clickable {
                                            if (isPartyGuest) {
                                                android.widget.Toast.makeText(context, "Server is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                                return@clickable
                                            }
                                            onToggleAutoServer(false)
                                            onSelectServer(srv)
                                            onDismiss()
                                        }
                                        .padding(vertical = 10.dp, horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = srv.serverName,
                                            color = if (isSelected) OttPrimary else Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                        Text(
                                            text = if (srv.isHls) "HLS, low latency" else "Direct",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 11.sp
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }

                PlayerSettingsTab.STREAM_INFO -> {
                    val info = streamPlaybackInfo
                    val vResText = if (info.width > 0 && info.height > 0) {
                        val tag = when {
                            info.height >= 2100 || info.width >= 3500 -> "4K UHD"
                            info.height >= 1400 || info.width >= 2400 -> "2K QHD"
                            info.height >= 1000 -> "FHD"
                            else -> "HD"
                        }
                        val fpsStr = if (info.fps > 1f) String.format(Locale.US, " @ %.2ffps", info.fps).replace(".00", "") else ""
                        "${info.width}×${info.height} ($tag)$fpsStr"
                    } else {
                        streamSpecLabel.ifBlank { "Buffering stream…" }
                    }
                    val vCodecText = buildString {
                        if (info.videoCodec.isNotBlank()) append(info.videoCodec)
                        if (info.bitDepth > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("${info.bitDepth}-bit")
                        }
                        if (info.videoBitrateBps > 0L) {
                            if (isNotEmpty()) append(" · ")
                            append(String.format(Locale.US, "%.1f Mbps", info.videoBitrateBps / 1_000_000.0))
                        }
                    }.ifBlank { "Auto" }
                    val audioChStr = when {
                        info.audioChannels >= 8 -> "7.1 ch"
                        info.audioChannels >= 6 -> "5.1 ch"
                        info.audioChannels == 2 -> "2.0 Stereo"
                        info.audioChannels == 1 -> "1.0 Mono"
                        info.audioChannels > 0 -> "${info.audioChannels} ch"
                        else -> ""
                    }
                    val audioText = buildString {
                        if (info.audioCodec.isNotBlank()) append(info.audioCodec)
                        if (audioChStr.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append(audioChStr)
                        }
                        if (info.audioSampleRateHz > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("${info.audioSampleRateHz / 1000} kHz")
                        }
                        if (info.audioBitrateBps > 0L) {
                            if (isNotEmpty()) append(" · ")
                            append("${info.audioBitrateBps / 1000} kbps")
                        }
                    }.ifBlank { "Default Audio" }

                    val rows = buildList {
                        add("Server" to listOfNotNull(serverName.takeIf { it.isNotBlank() }, info.container.takeIf { it.isNotBlank() }).joinToString(" · ").ifBlank { "Direct" })
                        add("Resolution" to vResText)
                        add("Video Codec" to vCodecText)
                        add("Dynamic Range" to info.colorFormat.ifBlank { "SDR" })
                        add("Audio Track" to audioText)
                        add("Surface" to if (useHdrSurfaceActive) "Native HDR SurfaceView" else "TextureView (Shaders/Upscaler)")
                        if (streamSpecLabel.isNotBlank()) {
                            add("Source Spec" to streamSpecLabel)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SubHeader(title = "Video Information", onBack = { onTabChange(PlayerSettingsTab.MAIN) }, onClose = onDismiss)
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))

                        rows.forEach { (k, v) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x0DFFFFFF))
                                    .padding(vertical = 9.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = k,
                                    color = Color(0xFF94A3B8),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(end = 12.dp)
                                )
                                Text(
                                    text = v,
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                    }
                }

                PlayerSettingsTab.ORIENTATION -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SubHeader(title = "Aspect Ratio", onBack = { onTabChange(PlayerSettingsTab.MAIN) }, onClose = onDismiss)
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))

                        val options = listOf(
                            Triple(AspectRatioFrameLayout.RESIZE_MODE_FIT, "Fit", "Original aspect ratio"),
                            Triple(AspectRatioFrameLayout.RESIZE_MODE_ZOOM, "Fill", "Crop to fill the screen"),
                            Triple(AspectRatioFrameLayout.RESIZE_MODE_FILL, "Stretch", "Stretch to the edges")
                        )

                        options.forEach { (mode, title, sub) ->
                            val isSelected = resizeMode == mode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) Color(0x1FFFFFFF) else Color.Transparent)
                                    .clickable {
                                        onSelectResizeMode(mode)
                                        onDismiss()
                                    }
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        color = if (isSelected) OttPrimary else Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(text = sub, color = OttSecondary, fontSize = 11.sp)
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }

                PlayerSettingsTab.SPEED -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SubHeader(title = "Playback Speed", onBack = { onTabChange(PlayerSettingsTab.MAIN) }, onClose = onDismiss)
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))

                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                            val isSelected = playbackSpeed == spd
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) Color(0x1FFFFFFF) else Color.Transparent)
                                    .clickable {
                                        onSelectSpeed(spd)
                                        onDismiss()
                                    }
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (spd == 1.0f) "1.0x (Normal)" else "${spd}x",
                                    color = if (isSelected) OttPrimary else Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }

                PlayerSettingsTab.AUDIO -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SubHeader(title = "Audio Track", onBack = { onTabChange(PlayerSettingsTab.MAIN) }, onClose = onDismiss)
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))

                        if (audioTracks.size > 1 || (audioTracks.isNotEmpty() && !showAnimeSubDubToggle)) {
                            if (externalAudioTracks.isNotEmpty() || showAnimeSubDubToggle) {
                                Text(
                                    text = "STREAM AUDIO TRACKS",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            audioTracks.forEach { track ->
                                val isSelected = track.isSelected
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) Color(0x1FFFFFFF) else Color.Transparent)
                                        .clickable {
                                            if (isPartyGuest) {
                                                android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                                return@clickable
                                            }
                                            onSelectAudio(track)
                                            onDismiss()
                                        }
                                        .padding(vertical = 10.dp, horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = track.label,
                                        color = if (isSelected) OttPrimary else Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        if (externalAudioTracks.isNotEmpty()) {
                            if (audioTracks.size > 1 || (audioTracks.isNotEmpty() && !showAnimeSubDubToggle)) {
                                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))
                                Text(
                                    text = "SERVER DUBS / SOURCES",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            externalAudioTracks.forEach { track ->
                                val isSelected = track.isSelected
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) Color(0x1FFFFFFF) else Color.Transparent)
                                        .clickable {
                                            if (isPartyGuest) {
                                                android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                                return@clickable
                                            }
                                            onSelectAudioTrack?.invoke(track)
                                            onDismiss()
                                        }
                                        .padding(vertical = 10.dp, horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = track.label,
                                        color = if (isSelected) OttPrimary else Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        if (externalAudioTracks.isEmpty() && showAnimeSubDubToggle) {
                            if (audioTracks.size > 1) {
                                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))
                            }
                            // Sub vs Dub stream switching
                            val options = listOf(
                                Triple(false, "Japanese (Sub)", true),
                                Triple(true, "English (Dub)", hasDubAvailable)
                            )
                            options.forEach { (targetDub, label, isAvailable) ->
                                val isSelected = (isDub == targetDub)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) Color(0x1FFFFFFF) else Color.Transparent)
                                        .clickable {
                                            if (isPartyGuest) {
                                                android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                                return@clickable
                                            }
                                            if (isDub != targetDub) {
                                                onSwitchAudioStream?.invoke(targetDub)
                                            }
                                            onDismiss()
                                        }
                                        .padding(vertical = 10.dp, horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = label,
                                            color = when {
                                                !isAvailable -> Color.White.copy(alpha = 0.38f)
                                                isSelected -> OttPrimary
                                                else -> Color.White
                                            },
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                        if (!isAvailable) {
                                            Text(
                                                text = "Unavailable on this server for this episode",
                                                color = Color.White.copy(alpha = 0.30f),
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }

                PlayerSettingsTab.THEME_PACKS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SubHeader(
                            title = "Player Theme Packs",
                            onBack = { onTabChange(PlayerSettingsTab.MAIN) },
                            onClose = onDismiss
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .height(1.dp)
                                .background(Color(0x14FFFFFF))
                        )

                        PlayerThemePack.values().forEach { pack ->
                            val isSelected = currentCustomization.themePack == pack
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) currentCustomization.accentColor.resolvedColor().copy(alpha = 0.20f) else Color.Transparent)
                                    .clickable {
                                        val newSettings = pack.applyTo(currentCustomization)
                                        onApplyCustomization(newSettings)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0x15FFFFFF)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = when (pack) {
                                                PlayerThemePack.ZENKAI_CLASSIC -> Icons.Default.PlayCircle
                                                PlayerThemePack.CYBER_TECH -> Icons.Default.FastForward
                                                PlayerThemePack.SAMURAI_BLADE -> Icons.Default.PlayArrow
                                                PlayerThemePack.MINIMAL_NEO -> Icons.Default.PlayArrow
                                                PlayerThemePack.RETRO_ARCADE -> Icons.Default.PlayCircle
                                            },
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.90f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    Column {
                                        Text(
                                            text = pack.displayName,
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = pack.description,
                                            color = Color(0xFF94A3B8),
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .height(1.dp)
                                .background(Color(0x14FFFFFF))
                        )

                        Text(
                            text = "PLAYER ACCENT COLOR",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayerAccentColor.entries.forEach { accent ->
                                val isColorSelected = currentCustomization.accentColor == accent
                                val swatchColor = accent.resolvedColor()
                                val swatchInk = com.nyyrox.aniverse.ui.components.contrastOnAccent(swatchColor)
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (accent == PlayerAccentColor.THEME_SYNC) {
                                                Modifier.background(
                                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                                        listOf(
                                                            com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brand,
                                                            com.nyyrox.aniverse.ui.theme.LocalAppColors.current.brandSecondary
                                                        )
                                                    )
                                                )
                                            } else {
                                                Modifier.background(swatchColor)
                                            }
                                        )
                                        .border(
                                            width = if (isColorSelected) 2.5.dp else 1.dp,
                                            color = if (isColorSelected) Color.White else Color(0x35FFFFFF),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            val newSettings = currentCustomization.copy(accentColor = accent)
                                            onApplyCustomization(newSettings)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isColorSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = accent.displayName,
                                            tint = swatchInk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }

                PlayerSettingsTab.GESTURES -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SubHeader(
                            title = "Player Gestures",
                            onBack = { onTabChange(PlayerSettingsTab.MAIN) },
                            onClose = onDismiss
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .height(1.dp)
                                .background(Color(0x14FFFFFF))
                        )

                        val g = currentCustomization.gestures

                        // Master Switch
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val targetMaster = !g.masterEnabled
                                    val newGestures = if (targetMaster) {
                                        g.copy(
                                            masterEnabled = true,
                                            volumeEnabled = true,
                                            brightnessEnabled = true,
                                            swipeSeekEnabled = true,
                                            holdTo2xEnabled = true,
                                            doubleTapSeekEnabled = true,
                                            pinchToZoomEnabled = true
                                        )
                                    } else {
                                        g.copy(masterEnabled = false)
                                    }
                                    onApplyCustomization(currentCustomization.copy(gestures = newGestures))
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "All Gestures",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (g.masterEnabled) "On" else "Off",
                                    color = if (g.masterEnabled) Color(0xFFE2E8F0) else Color(0x80FFFFFF),
                                    fontSize = 11.5.sp
                                )
                            }
                            CxSwitch(
                                checked = g.masterEnabled,
                                onCheckedChange = { isChecked ->
                                    val newGestures = if (isChecked) {
                                        g.copy(
                                            masterEnabled = true,
                                            volumeEnabled = true,
                                            brightnessEnabled = true,
                                            swipeSeekEnabled = true,
                                            holdTo2xEnabled = true,
                                            doubleTapSeekEnabled = true,
                                            pinchToZoomEnabled = true
                                        )
                                    } else {
                                        g.copy(masterEnabled = false)
                                    }
                                    onApplyCustomization(currentCustomization.copy(gestures = newGestures))
                                }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .height(1.dp)
                                .background(Color(0x14FFFFFF))
                        )

                        Text(
                            text = "Gestures",
                            color = Color(0x80FFFFFF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )

                        GestureToggleRow(
                            icon = Icons.Default.VolumeUp,
                            title = "Volume",
                            subtitle = "Swipe up or down on the right",
                            checked = g.masterEnabled && g.volumeEnabled,
                            masterEnabled = g.masterEnabled,
                            onCheckedChange = { isChecked ->
                                val newGestures = g.copy(
                                    masterEnabled = if (isChecked) true else g.masterEnabled,
                                    volumeEnabled = isChecked
                                )
                                onApplyCustomization(currentCustomization.copy(gestures = newGestures))
                            }
                        )

                        GestureToggleRow(
                            icon = Icons.Default.BrightnessMedium,
                            title = "Brightness",
                            subtitle = "Swipe up or down on the left",
                            checked = g.masterEnabled && g.brightnessEnabled,
                            masterEnabled = g.masterEnabled,
                            onCheckedChange = { isChecked ->
                                val newGestures = g.copy(
                                    masterEnabled = if (isChecked) true else g.masterEnabled,
                                    brightnessEnabled = isChecked
                                )
                                onApplyCustomization(currentCustomization.copy(gestures = newGestures))
                            }
                        )

                        GestureToggleRow(
                            icon = Icons.Default.FastForward,
                            title = "Swipe to Seek",
                            subtitle = "Swipe sideways to scrub",
                            checked = g.masterEnabled && g.swipeSeekEnabled,
                            masterEnabled = g.masterEnabled,
                            onCheckedChange = { isChecked ->
                                val newGestures = g.copy(
                                    masterEnabled = if (isChecked) true else g.masterEnabled,
                                    swipeSeekEnabled = isChecked
                                )
                                onApplyCustomization(currentCustomization.copy(gestures = newGestures))
                            }
                        )

                        GestureToggleRow(
                            icon = Icons.Default.Speed,
                            title = "Hold for 2x",
                            subtitle = "Press and hold to speed up",
                            checked = g.masterEnabled && g.holdTo2xEnabled,
                            masterEnabled = g.masterEnabled,
                            onCheckedChange = { isChecked ->
                                val newGestures = g.copy(
                                    masterEnabled = if (isChecked) true else g.masterEnabled,
                                    holdTo2xEnabled = isChecked
                                )
                                onApplyCustomization(currentCustomization.copy(gestures = newGestures))
                            }
                        )

                        GestureToggleRow(
                            icon = Icons.Default.Forward10,
                            title = "Double Tap",
                            subtitle = "Sides skip 10s, center pauses",
                            checked = g.masterEnabled && g.doubleTapSeekEnabled,
                            masterEnabled = g.masterEnabled,
                            onCheckedChange = { isChecked ->
                                val newGestures = g.copy(
                                    masterEnabled = if (isChecked) true else g.masterEnabled,
                                    doubleTapSeekEnabled = isChecked
                                )
                                onApplyCustomization(currentCustomization.copy(gestures = newGestures))
                            }
                        )

                        GestureToggleRow(
                            icon = Icons.Default.AspectRatio,
                            title = "Pinch to Fit",
                            subtitle = "Pinch to change aspect ratio",
                            checked = g.masterEnabled && g.pinchToZoomEnabled,
                            masterEnabled = g.masterEnabled,
                            onCheckedChange = { isChecked ->
                                val newGestures = g.copy(
                                    masterEnabled = if (isChecked) true else g.masterEnabled,
                                    pinchToZoomEnabled = isChecked
                                )
                                onApplyCustomization(currentCustomization.copy(gestures = newGestures))
                            }
                        )

                        Spacer(Modifier.height(4.dp))
                    }
                }

PlayerSettingsTab.PICTURE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SubHeader(
                            title = "Visual Enhancements",
                            onBack = { onTabChange(PlayerSettingsTab.MAIN) },
                            onClose = onDismiss
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .height(1.dp)
                                .background(Color(0x14FFFFFF))
                        )

                        Text(
                            text = "HDR OUTPUT MODE",
                            color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x14FFFFFF))
                                .clickable { onToggleHdrSurface(!hdrSurfaceEnabled) }
                                .padding(vertical = 10.dp, horizontal = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Native HDR Hardware Surface",
                                    color = if (hdrSurfaceEnabled) OttPrimary else Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when {
                                        !hdrSurfaceEnabled -> "Disabled (using TextureView)"
                                        useHdrSurfaceActive -> "Active: True HDR10 / HDR10+ / Dolby Vision via SurfaceView"
                                        else -> "Paused while Upscaler or Color Filters use TextureView"
                                    },
                                    color = if (useHdrSurfaceActive) Color(0xFF34D399) else Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp
                                )
                            }
                            CxSwitch(
                                checked = hdrSurfaceEnabled,
                                onCheckedChange = { onToggleHdrSurface(it) }
                            )
                        }
                        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))

                        Text(
                            text = "UPSCALER" + if (Build.VERSION.SDK_INT < 33) "  (needs Android 13+)" else "",
                            color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                        UpscaleLevel.entries.forEach { l ->
                            val sel = upscaleLevel == l
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) Color(0x1FFFFFFF) else Color.Transparent)
                                    .clickable { onUpscaleChange(l) }
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(l.label, color = if (sel) OttPrimary else Color.White, fontSize = 14.sp,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                                    Text(l.desc, color = OttSecondary, fontSize = 11.sp, lineHeight = 14.sp)
                                }
                                if (sel) Icon(Icons.Default.Check, null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))

                        Text(
                            text = "COLOR & CONTRAST PRESETS",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )

                        val presetDescriptions = mapOf(
                            "off" to "Standard untouched video colors",
                            "vibrant" to "Richer anime colors and enhanced saturation",
                            "cinema" to "Expanded dynamic range and cinema contrast",
                            "sharp" to "Crisp outlines and edge definition",
                            "warm" to "Reduced blue light with soft amber tones"
                        )

                        VIDEO_FILTER_PRESETS.forEach { p ->
                            val isSelected = videoFilters.preset == p.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) Color(0x1FFFFFFF) else Color.Transparent)
                                    .clickable {
                                        onVideoFiltersChange(videoFilters.copy(preset = p.id))
                                    }
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = p.label,
                                        color = if (isSelected) OttPrimary else Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = presetDescriptions[p.id] ?: "",
                                        color = OttSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = OttPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .height(1.dp)
                                .background(Color(0x14FFFFFF))
                        )

                        // Brightness Slider
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Brightness",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${videoFilters.brightness}%",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Slider(
                            value = videoFilters.brightness.toFloat(),
                            onValueChange = { newVal ->
                                onVideoFiltersChange(videoFilters.copy(brightness = newVal.toInt()))
                            },
                            valueRange = 70f..130f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color(0x99FFFFFF),
                                inactiveTrackColor = Color(0x28FFFFFF)
                            ),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(24.dp)
                        )

                        // Contrast Slider
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Contrast",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${videoFilters.contrast}%",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Slider(
                            value = videoFilters.contrast.toFloat(),
                            onValueChange = { newVal ->
                                onVideoFiltersChange(videoFilters.copy(contrast = newVal.toInt()))
                            },
                            valueRange = 70f..140f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color(0x99FFFFFF),
                                inactiveTrackColor = Color(0x28FFFFFF)
                            ),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(24.dp)
                        )

                        // Color Saturation Slider
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Color Saturation",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${videoFilters.saturation}%",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Slider(
                            value = videoFilters.saturation.toFloat(),
                            onValueChange = { newVal ->
                                onVideoFiltersChange(videoFilters.copy(saturation = newVal.toInt()))
                            },
                            valueRange = 70f..160f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color(0x99FFFFFF),
                                inactiveTrackColor = Color(0x28FFFFFF)
                            ),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(24.dp)
                        )

                        // Reset visual shaders button
                        if (!videoFilters.isDefault) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x1FFFFFFF))
                                    .clickable {
                                        onVideoFiltersChange(VideoFiltersState())
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RestartAlt,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Reset visual shaders",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                    }
                }

                PlayerSettingsTab.SLEEP_TIMER -> {
                    SleepTimerSettingsTabContent(
                        sleepTimerMinutes = sleepTimerMinutes,
                        sleepTimerRemainingSec = sleepTimerRemainingSec,
                        onSelectSleepTimer = onSelectSleepTimer,
                        onBack = { onTabChange(PlayerSettingsTab.MAIN) },
                        onDismiss = onDismiss
                    )
                }

                PlayerSettingsTab.SEARCH_MATCH -> {
                    SourceSearchSettingsTabContent(
                        initialSearchQuery = initialSearchQuery,
                        serverName = serverName,
                        onSearchSource = onSearchSource,
                        onPickSearchMatch = onPickSearchMatch,
                        onBack = { onTabChange(PlayerSettingsTab.MAIN) },
                        onDismiss = onDismiss
                    )
                }

                PlayerSettingsTab.DECODER -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SubHeader(title = "Video Decoder", onBack = { onTabChange(PlayerSettingsTab.MAIN) }, onClose = onDismiss)
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))
                        val decoderOptions = listOf(
                            Triple("auto", "System (Auto)", "Use device default with automatic fallback"),
                            Triple("hw", "Hardware (HW)", "Prefer hardware MediaCodec acceleration"),
                            Triple("sw", "Software (SW)", "Prefer software decoding for tricky codecs")
                        )
                        decoderOptions.forEach { (modeId, titleLabel, desc) ->
                            val isSelected = decoderMode.equals(modeId, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) Color(0x1FFFFFFF) else Color.Transparent)
                                    .clickable {
                                        onSelectDecoderMode(modeId)
                                        onTabChange(PlayerSettingsTab.MAIN)
                                    }
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = titleLabel,
                                        color = if (isSelected) OttPrimary else Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = desc,
                                        color = OttSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.Check, null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepTimerSettingsTabContent(
    sleepTimerMinutes: Int,
    sleepTimerRemainingSec: Int,
    onSelectSleepTimer: (Int) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SubHeader(title = "Sleep Timer", onBack = onBack, onClose = onDismiss)
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color(0x14FFFFFF)))
        val timerOptions = listOf(
            0 to "Off",
            15 to "15 minutes",
            30 to "30 minutes",
            45 to "45 minutes",
            60 to "1 hour",
            90 to "1 hour 30 min",
            -1 to "End of current episode"
        )
        timerOptions.forEach { (mins, label) ->
            val isSelected = sleepTimerMinutes == mins
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) Color(0x1FFFFFFF) else Color.Transparent)
                    .zenkaiFocus(RoundedCornerShape(10.dp))
                    .clickable {
                        onSelectSleepTimer(mins)
                        onDismiss()
                    }
                    .padding(vertical = 10.dp, horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = label,
                        color = if (isSelected) OttPrimary else Color.White,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                    if (isSelected && mins > 0 && sleepTimerRemainingSec > 0) {
                        val remMin = sleepTimerRemainingSec / 60
                        val remSec = sleepTimerRemainingSec % 60
                        Text(
                            text = String.format(Locale.US, "%d:%02d remaining", remMin, remSec),
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                    }
                }
                if (isSelected) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = OttPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun SourceSearchSettingsTabContent(
    initialSearchQuery: String,
    serverName: String,
    onSearchSource: (suspend (String) -> List<com.nyyrox.aniverse.data.movie.MovieManualCandidate>)?,
    onPickSearchMatch: ((com.nyyrox.aniverse.data.movie.MovieManualCandidate) -> Unit)?,
    onBack: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember(initialSearchQuery) { mutableStateOf(initialSearchQuery) }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<com.nyyrox.aniverse.data.movie.MovieManualCandidate>>(emptyList()) }
    var errText by remember { mutableStateOf<String?>(null) }
    val searchScope = rememberCoroutineScope()

    fun triggerSearch(qText: String) {
        val clean = qText.trim()
        if (clean.length < 2) {
            errText = "Enter at least 2 characters"
            results = emptyList()
            return
        }
        val searcher = onSearchSource ?: return
        searching = true
        errText = null
        searchScope.launch {
            val hits = runCatching { searcher(clean) }.getOrDefault(emptyList())
            searching = false
            results = hits
            if (hits.isEmpty()) {
                errText = "No matches found on ${serverName.ifBlank { "source" }}"
            }
        }
    }

    LaunchedEffect(Unit) {
        if (query.trim().length >= 2 && results.isEmpty() && onSearchSource != null) {
            triggerSearch(query)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SubHeader(title = "Search ${serverName.ifBlank { "Source" }}", onBack = onBack, onClose = onDismiss)
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).height(1.dp).background(Color(0x14FFFFFF)))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x18FFFFFF))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (query.isEmpty()) {
                    Text("Search title directly...", color = Color(0x80FFFFFF), fontSize = 13.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 13.sp),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { triggerSearch(query) }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .clickable(enabled = !searching) { triggerSearch(query) },
                contentAlignment = Alignment.Center
            ) {
                if (searching) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                } else {
                    Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.Black, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (!errText.isNullOrBlank()) {
            Text(errText.orEmpty(), color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp))
        }

        results.forEach { cand ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x12FFFFFF))
                    .zenkaiFocus(RoundedCornerShape(10.dp))
                    .clickable {
                        onDismiss()
                        onPickSearchMatch?.invoke(cand)
                    }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x18FFFFFF)),
                    contentAlignment = Alignment.Center
                ) {
                    if (cand.posterUrl.startsWith("http")) {
                        AsyncImage(
                            model = cand.posterUrl,
                            contentDescription = null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color(0x70FFFFFF),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cand.title,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOfNotNull(cand.year?.toString(), cand.type.uppercase()).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(meta, color = Color(0xFF94A3B8), fontSize = 11.sp)
                    }
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0x80FFFFFF), modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun GestureToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    masterEnabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) Color.White else Color(0x80FFFFFF),
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = title,
                    color = if (masterEnabled) Color.White else Color(0x99FFFFFF),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    color = Color(0x80FFFFFF),
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                )
            }
        }
        CxSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

// ───────────────────────── Standalone UI kit (no external UI dependencies) ─────────────────────────

private class CxHost { var hostWidth by mutableIntStateOf(0) }

@Composable
private fun CxPill(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) { onClick() } else Modifier
            )
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) { content() }
}

@Composable
private fun CxPillIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?,
    onClick: (Rect) -> Unit,
    iconSize: androidx.compose.ui.unit.Dp = 19.dp,
    tint: Color = Color.White
) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    Box(
        modifier = Modifier
            .size(36.dp)
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(bounded = false, radius = 18.dp)
            ) { onClick(bounds) },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun CxIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: androidx.compose.ui.unit.Dp = 48.dp,
    isHero: Boolean = false,
    content: @Composable () -> Unit
) {
    if (isHero) {
        androidx.compose.material3.FilledIconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.size(size),
            colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                containerColor = Color.White.copy(alpha = 0.18f), contentColor = Color.White
            ),
            content = content
        )
    } else {
        androidx.compose.material3.IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.size(size).graphicsLayer { alpha = if (enabled) 1f else 0.38f },
            content = content
        )
    }
}

@Composable
private fun CxPlayPause(isPlaying: Boolean, modifier: Modifier = Modifier, tint: Color = Color.White) {
    Icon(
        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
        contentDescription = if (isPlaying) "Pause" else "Play",
        tint = tint,
        modifier = modifier
    )
}

@Composable
private fun CxSeekIcon(isForward: Boolean, modifier: Modifier = Modifier, tint: Color = Color.White, fontSize: androidx.compose.ui.unit.TextUnit = 9.sp) {
    Icon(
        imageVector = if (isForward) Icons.Default.Forward10 else Icons.Default.Replay10,
        contentDescription = if (isForward) "Forward 10s" else "Rewind 10s",
        tint = tint,
        modifier = modifier
    )
}

@Composable
private fun CxSeekbar(
    style: Any?,
    palette: Any?,
    accentColor: Color,
    playedFrac: Float,
    bufferedFrac: Float,
    isScrubbing: Boolean,
    heightDp: Float,
    modifier: Modifier = Modifier
) {
    val handle by animateFloatAsState(if (isScrubbing) 2f else 4f, tween(120), label = "cxThumb")
    Canvas(modifier = modifier.height(28.dp).progressSemantics(playedFrac.coerceIn(0f, 1f))) {
        val h = heightDp.dp.toPx().coerceAtLeast(4.dp.toPx())
        val x = size.width * playedFrac.coerceIn(0f, 1f)
        val gap = 5.dp.toPx()
        fun track(from: Float, to: Float, color: Color) {
            if (to > from) drawRoundRect(
                color,
                androidx.compose.ui.geometry.Offset(from, (size.height - h) / 2f),
                androidx.compose.ui.geometry.Size(to - from, h),
                androidx.compose.ui.geometry.CornerRadius(h / 2f)
            )
        }
        track(x + gap, size.width, Color(0x40FFFFFF))
        track(x + gap, size.width * bufferedFrac.coerceIn(0f, 1f), Color(0x66FFFFFF))
        track(0f, x - gap, accentColor)
        val w = handle.dp.toPx()
        drawRoundRect(
            accentColor,
            androidx.compose.ui.geometry.Offset(x - w / 2f, (size.height - 22.dp.toPx()) / 2f),
            androidx.compose.ui.geometry.Size(w, 22.dp.toPx()),
            androidx.compose.ui.geometry.CornerRadius(w / 2f)
        )
    }
}

@Composable
private fun CxLoader(modifier: Modifier = Modifier, accentColor: Color = Color.White, subtitle: String? = null) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CircularProgressIndicator(modifier = Modifier.size(40.dp), color = accentColor, trackColor = Color(0x2EFFFFFF), strokeWidth = 3.dp)
        if (subtitle != null) Text(subtitle, color = Color(0x99FFFFFF), fontSize = 11.sp)
    }
}

@Composable
private fun CxActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 40.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(bounded = false, radius = size / 2)
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun CxSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    androidx.compose.material3.Switch(checked = checked, onCheckedChange = onCheckedChange)
}

@Composable
private fun CxStepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            androidx.compose.material3.FilledTonalIconButton(onClick = onMinus) {
                Text("-", fontSize = 18.sp)
            }
            Text(value, color = Color(0xCCFFFFFF), fontSize = 12.5.sp, modifier = Modifier.widthIn(min = 44.dp), textAlign = TextAlign.Center)
            androidx.compose.material3.FilledTonalIconButton(onClick = onPlus) {
                Text("+", fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun CxToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChange(!checked) }.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        CxSwitch(checked, onChange)
    }
}

@Composable
private fun VlcAudioSubtitleSheet(
    availableSubtitles: List<SubtitleTrack>,
    serverName: String,
    isCaptionsEnabled: Boolean,
    activeCaptionTitle: String,
    activeSubtitleUrl: String?,
    downloadingSubtitleId: String?,
    playStatus: CaptionPlayStatus,
    errorText: String?,
    selectedSubtitleId: String?,
    subSyncMs: Long,
    onAdjustSync: (Long) -> Unit,
    onResetSync: () -> Unit,
    onSelectSubtitle: (SubtitleTrack) -> Unit,
    onTurnOffCaptions: () -> Unit,
    onOpenCaptionSettings: () -> Unit,
    onOpenDialoguePanel: () -> Unit,
    onUploadClick: () -> Unit,
    audioTracks: List<AudioTrackInfo>,
    onSelectAudio: (AudioTrackInfo) -> Unit,
    externalAudioTracks: List<CinePlayerAudioOption>,
    onSelectAudioTrack: (CinePlayerAudioOption) -> Unit,
    isDub: Boolean,
    hasDubAvailable: Boolean,
    onSwitchAudioStream: ((Boolean) -> Unit)?,
    availableServers: List<StreamServerOption>,
    isPartyGuest: Boolean,
    onDismiss: () -> Unit
) {
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val deviceProfile = LocalZenkaiDeviceProfile.current
    val isLandscapeWide = cfg.screenWidthDp >= 560 && cfg.screenWidthDp > cfg.screenHeightDp
    val context = LocalContext.current
    val showAnimeSubDubToggle = shouldShowAnimeSubDubToggle(
        onSwitchAudioStreamPresent = onSwitchAudioStream != null,
        hasExternalAudioTracks = externalAudioTracks.isNotEmpty(),
        serverName = serverName,
        availableServerIdsAndNames = availableServers.map { it.serverId to it.serverName }
    )

    val groups = remember(availableSubtitles, serverName) {
        val srvLow = serverName.lowercase(Locale.US)
        availableSubtitles
            .groupBy { SubtitleRepository.normalizeLanguage(it.language) }
            .mapValues { (_, list) ->
                list.sortedBy { tr ->
                    val srcLow = tr.source.lowercase(Locale.US)
                    when {
                        srvLow.isNotBlank() && srcLow.contains(srvLow) -> 0
                        srcLow == "downloaded" -> 0
                        srcLow != "opensubtitles" && srcLow != "embedded" -> 1
                        srcLow == "embedded" -> 2
                        else -> 3
                    }
                }
            }
            .toList()
            .sortedWith(
                compareByDescending<Pair<String, List<SubtitleTrack>>> { (_, list) ->
                    srvLow.isNotBlank() && list.any { it.source.lowercase(Locale.US).contains(srvLow) }
                }
                    .thenByDescending { it.first == "English" }
                    .thenBy { it.first }
            )
    }
    val activeLang = availableSubtitles
        .firstOrNull { isCaptionsEnabled && it.url == activeSubtitleUrl }
        ?.let { SubtitleRepository.normalizeLanguage(it.language) }
    var expanded by remember(groups.size) {
        mutableStateOf(setOfNotNull(activeLang ?: if (groups.size == 1) groups[0].first else null))
    }
    val loadingLabel = availableSubtitles.firstOrNull { it.id == downloadingSubtitleId }?.label

    @Composable
    fun AudioColumnContent(modifier: Modifier = Modifier) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "AUDIO TRACK",
                color = Color(0xFF9A9AA0),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
            if (showAnimeSubDubToggle && onSwitchAudioStream != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(Triple(false, "Japanese (Sub)", true), Triple(true, if (hasDubAvailable) "English (Dub)" else "Dub (N/A)", hasDubAvailable)).forEach { (wantDub, label, avail) ->
                        val isSel = isDub == wantDub
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (isSel) Color.White else Color(0xFF1C1C1F))
                                .zenkaiFocus(CircleShape)
                                .clickable(enabled = avail) {
                                    if (isPartyGuest) {
                                        android.widget.Toast.makeText(context, "Audio mode is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                                    } else if (isDub != wantDub && avail) {
                                        onSwitchAudioStream(wantDub)
                                    }
                                }
                                .padding(vertical = 9.dp, horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = when {
                                    !avail -> Color(0x45FFFFFF)
                                    isSel -> Color.Black
                                    else -> Color.White
                                },
                                fontSize = 12.5.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            if (externalAudioTracks.isNotEmpty()) {
                externalAudioTracks.forEach { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (track.isSelected) Color(0xFF232326) else Color(0xFF1C1C1F))
                            .zenkaiFocus(RoundedCornerShape(14.dp))
                            .clickable { onSelectAudioTrack(track) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = track.label,
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = if (track.isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (track.isSelected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            if (audioTracks.isNotEmpty()) {
                audioTracks.forEach { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (track.isSelected) Color(0xFF232326) else Color(0xFF1C1C1F))
                            .zenkaiFocus(RoundedCornerShape(14.dp))
                            .clickable { onSelectAudio(track) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                            Text(
                                text = track.label,
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = if (track.isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val chHint = when {
                                track.channelCount >= 8 -> "7.1"
                                track.channelCount >= 6 -> "5.1"
                                track.channelCount == 2 -> "Stereo"
                                else -> ""
                            }
                            if (chHint.isNotBlank()) {
                                Text(chHint, color = Color(0xFF9A9AA0), fontSize = 10.5.sp)
                            }
                        }
                        if (track.isSelected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            if (externalAudioTracks.isEmpty() && audioTracks.isEmpty() && !showAnimeSubDubToggle) {
                Text(
                    text = "Default stream audio",
                    color = Color(0x99FFFFFF),
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }

    @Composable
    fun SubtitlesColumnContent(modifier: Modifier = Modifier) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SUBTITLES",
                    color = Color(0xFF9A9AA0),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${if (subSyncMs > 0) "+" else ""}${String.format(Locale.US, "%.1fs", subSyncMs / 1000f)}",
                        color = if (subSyncMs != 0L) Color.White else Color(0xFF9A9AA0),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { if (subSyncMs != 0L) onResetSync() }
                    )
                    Box(
                        modifier = Modifier.clip(CircleShape).background(Color(0xFF1C1C1F)).clickable { onAdjustSync(-500L) }.padding(horizontal = 8.dp, vertical = 3.dp)
                    ) { Text("-0.5s", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    Box(
                        modifier = Modifier.clip(CircleShape).background(Color(0xFF1C1C1F)).clickable { onAdjustSync(500L) }.padding(horizontal = 8.dp, vertical = 3.dp)
                    ) { Text("+0.5s", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
            }

            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickTile(Icons.Outlined.Settings, "Style", onOpenCaptionSettings, Modifier.weight(1f))
                QuickTile(Icons.Default.Search, "Transcript", onOpenDialoguePanel, Modifier.weight(1f))
                QuickTile(Icons.Default.Add, "Upload", onUploadClick, Modifier.weight(1f))
            }

            when {
                downloadingSubtitleId != null -> CxStatusBanner("Downloading ${loadingLabel ?: "subtitle"}...", loading = true, error = false)
                playStatus == CaptionPlayStatus.ERROR -> CxStatusBanner(errorText ?: "Subtitle failed to load", loading = false, error = true)
                playStatus == CaptionPlayStatus.PLAYING && isCaptionsEnabled -> CxStatusBanner("Active: $activeCaptionTitle", loading = false, error = false)
            }

            CxSubtitleRow("Off", "", active = !isCaptionsEnabled, loading = false, error = false) { onTurnOffCaptions() }

            groups.forEach { (lang, subs) ->
                val open = lang in expanded
                CxLangHeader(
                    name = lang,
                    count = subs.size,
                    open = open,
                    hasActive = subs.any { isCaptionsEnabled && it.url == activeSubtitleUrl },
                    loading = subs.any { it.id == downloadingSubtitleId }
                ) { expanded = if (open) expanded - lang else expanded + lang }
                if (open) {
                    subs.forEach { sub ->
                        val isLoading = downloadingSubtitleId == sub.id
                        val isError = !isLoading && playStatus == CaptionPlayStatus.ERROR && selectedSubtitleId == sub.id
                        val isActive = !isLoading && isCaptionsEnabled && activeSubtitleUrl == sub.url
                        CxSubtitleRow(
                            title = sub.label,
                            subtitle = when {
                                isLoading -> "Downloading..."
                                isError -> "${errorText ?: "Failed"}. Tap to retry"
                                else -> sub.source
                            },
                            active = isActive,
                            loading = isLoading,
                            error = isError,
                            modifier = Modifier.padding(start = 10.dp)
                        ) { if (!isLoading) onSelectSubtitle(sub) }
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ApplyCineDialogBlurAndInsets(blurRadiusPx = 26)
        val blurActive = rememberCrossWindowBlur()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { onDismiss() } }
        ) {
            val modalWidth = when {
                deviceProfile.isTv || deviceProfile.isTablet -> 740.dp
                isLandscapeWide -> 660.dp
                else -> 540.dp
            }
            val maxModalHeight = (cfg.screenHeightDp * (if (isLandscapeWide) 0.86f else 0.76f)).dp
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(if (isLandscapeWide) Modifier.displayCutoutPadding() else Modifier)
                    .navigationBarsPadding()
                    .padding(horizontal = if (isLandscapeWide) 16.dp else 8.dp, vertical = if (isLandscapeWide) 12.dp else 8.dp)
                    .widthIn(max = modalWidth)
                    .fillMaxWidth()
                    .heightIn(max = maxModalHeight)
                    .cineFrostedSurface(RoundedCornerShape(if (isLandscapeWide) 20.dp else 22.dp), isBlurBehindActive = blurActive)
                    .focusGroup()
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Audio & Subtitles",
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp).zenkaiFocus(CircleShape)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0x14FFFFFF)))
                Spacer(Modifier.height(10.dp))

                if (isLandscapeWide) {
                    // VLC 2-Column Side-by-Side Layout for Landscape Phone / Tablet / TV
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.43f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            AudioColumnContent(Modifier.fillMaxWidth())
                        }
                        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color(0x14FFFFFF)))
                        Column(
                            modifier = Modifier
                                .weight(0.57f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            SubtitlesColumnContent(Modifier.fillMaxWidth())
                        }
                    }
                } else {
                    // Single Scrollable Layout on Portrait Phone
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AudioColumnContent(Modifier.fillMaxWidth())
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0x14FFFFFF)))
                        SubtitlesColumnContent(Modifier.fillMaxWidth())
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CxSubtitlesModal(
    availableSubtitles: List<SubtitleTrack>,
    serverName: String = "",
    isCaptionsEnabled: Boolean,
    activeCaptionTitle: String,
    activeSubtitleUrl: String?,
    downloadingSubtitleId: String?,
    playStatus: CaptionPlayStatus,
    errorText: String?,
    selectedSubtitleId: String?,
    onSelectSubtitle: (SubtitleTrack) -> Unit,
    onTurnOffCaptions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDialoguePanel: () -> Unit,
    onUploadClick: () -> Unit,
    onDismiss: () -> Unit,
    anchor: Rect? = null
) {
    val groups = remember(availableSubtitles, serverName) {
        val srvLow = serverName.lowercase(Locale.US)
        availableSubtitles
            .groupBy { SubtitleRepository.normalizeLanguage(it.language) }
            .mapValues { (_, list) ->
                list.sortedBy { tr ->
                    val srcLow = tr.source.lowercase(Locale.US)
                    when {
                        srvLow.isNotBlank() && srcLow.contains(srvLow) -> 0
                        srcLow == "downloaded" -> 0
                        srcLow != "opensubtitles" && srcLow != "embedded" -> 1
                        srcLow == "embedded" -> 2
                        else -> 3
                    }
                }
            }
            .toList()
            .sortedWith(
                compareByDescending<Pair<String, List<SubtitleTrack>>> { (_, list) ->
                    srvLow.isNotBlank() && list.any { it.source.lowercase(Locale.US).contains(srvLow) }
                }
                    .thenByDescending { it.first == "English" }
                    .thenBy { it.first }
            )
    }
    val activeLang = availableSubtitles
        .firstOrNull { isCaptionsEnabled && it.url == activeSubtitleUrl }
        ?.let { SubtitleRepository.normalizeLanguage(it.language) }
    var expanded by remember(groups.size) {
        mutableStateOf(setOfNotNull(activeLang ?: if (groups.size == 1) groups[0].first else null))
    }
    val loadingLabel = availableSubtitles.firstOrNull { it.id == downloadingSubtitleId }?.label

    PlayerPanel(onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Captions", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickTile(Icons.Outlined.Settings, "Style", { onOpenSettings() }, Modifier.weight(1f))
                QuickTile(Icons.Default.Search, "Transcript", { onOpenDialoguePanel() }, Modifier.weight(1f))
                QuickTile(Icons.Default.Add, "Upload", { onUploadClick() }, Modifier.weight(1f))
            }

            // Status banner: downloading / error / active
            when {
                downloadingSubtitleId != null -> CxStatusBanner("Downloading ${loadingLabel ?: "subtitle"}...", loading = true, error = false)
                playStatus == CaptionPlayStatus.ERROR -> CxStatusBanner(errorText ?: "Subtitle failed to load", loading = false, error = true)
                playStatus == CaptionPlayStatus.PLAYING && isCaptionsEnabled -> CxStatusBanner("Showing $activeCaptionTitle", loading = false, error = false)
            }

            LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item { CxSubtitleRow("Off", "", active = !isCaptionsEnabled, loading = false, error = false) { onTurnOffCaptions() } }
                groups.forEach { (lang, subs) ->
                    val open = lang in expanded
                    item(key = "g_$lang") {
                        CxLangHeader(
                            name = lang,
                            count = subs.size,
                            open = open,
                            hasActive = subs.any { isCaptionsEnabled && it.url == activeSubtitleUrl },
                            loading = subs.any { it.id == downloadingSubtitleId }
                        ) { expanded = if (open) expanded - lang else expanded + lang }
                    }
                    if (open) {
                        itemsIndexed(subs) { _, sub ->
                            val isLoading = downloadingSubtitleId == sub.id
                            val isError = !isLoading && playStatus == CaptionPlayStatus.ERROR && selectedSubtitleId == sub.id
                            val isActive = !isLoading && isCaptionsEnabled && activeSubtitleUrl == sub.url
                            CxSubtitleRow(
                                title = sub.label,
                                subtitle = when {
                                    isLoading -> "Downloading..."
                                    isError -> "${errorText ?: "Failed"}. Tap to retry"
                                    else -> sub.source
                                },
                                active = isActive,
                                loading = isLoading,
                                error = isError,
                                modifier = Modifier.padding(start = 12.dp)
                            ) { if (!isLoading) onSelectSubtitle(sub) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CxStatusBanner(text: String, loading: Boolean, error: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (error) Color(0x26F87171) else Color(0x14FFFFFF))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (loading) CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
            else Icon(
                if (error) Icons.Default.Close else Icons.Default.Check,
                contentDescription = null,
                tint = if (error) Color(0xFFF87171) else Color(0xFF30D158),
                modifier = Modifier.size(16.dp)
            )
            Text(text, color = if (error) Color(0xFFFCA5A5) else Color(0xE6FFFFFF), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp), color = Color.White, trackColor = Color(0x1AFFFFFF))
    }
}

@Composable
private fun CxLangHeader(name: String, count: Int, open: Boolean, hasActive: Boolean, loading: Boolean, onClick: () -> Unit) {
    val rot by animateFloatAsState(if (open) 180f else 0f, tween(160), label = "cxChevron")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x0FFFFFFF))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(8.dp))
        Text("$count", color = Color(0x80FFFFFF), fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        if (loading) CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
        else if (hasActive) Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF30D158), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color(0xB3FFFFFF), modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = rot })
    }
}

@Composable
private fun CxSubtitleRow(
    title: String,
    subtitle: String,
    active: Boolean,
    loading: Boolean,
    error: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (error) Color(0x1AF87171) else if (active) Color(0x1FFFFFFF) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotEmpty()) Text(
                subtitle,
                color = if (error) Color(0xFFFCA5A5) else Color(0x80FFFFFF),
                fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
        when {
            loading -> CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
            error -> Icon(Icons.Default.Close, contentDescription = "Failed", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
            active -> Icon(Icons.Default.Check, contentDescription = "Active", tint = Color(0xFF30D158), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun CxCaptionSettings(
    captionConfig: CaptionCustomization,
    onConfigChange: (CaptionCustomization) -> Unit,
    isCaptionsEnabled: Boolean,
    onToggleCaptions: (Boolean) -> Unit,
    subSyncMs: Long,
    onAdjustSync: (Long) -> Unit,
    onResetSync: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = captionConfig
    val swatches = listOf(Color.White, Color(0xFFFDE047), Color(0xFF67E8F9), Color(0xFF86EFAC))
    PlayerPanel(onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Caption Style", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
            CxToggleRow("Show captions", isCaptionsEnabled, onToggleCaptions)
            CxStepper("Size", "${(c.sizeScale * 100).roundToInt()}%",
                { onConfigChange(c.copy(sizeScale = (c.sizeScale - 0.1f).coerceAtLeast(0.6f), sizePreset = "Custom")) },
                { onConfigChange(c.copy(sizeScale = (c.sizeScale + 0.1f).coerceAtMost(2f), sizePreset = "Custom")) })
            CxStepper("Background", "${(c.bgAlpha * 100).roundToInt()}%",
                { onConfigChange(c.copy(bgAlpha = (c.bgAlpha - 0.1f).coerceAtLeast(0f))) },
                { onConfigChange(c.copy(bgAlpha = (c.bgAlpha + 0.1f).coerceAtMost(1f))) })
            CxStepper("Height", "${c.bottomPaddingDp.roundToInt()}dp",
                { onConfigChange(c.copy(bottomPaddingDp = (c.bottomPaddingDp - 6f).coerceAtLeast(0f))) },
                { onConfigChange(c.copy(bottomPaddingDp = (c.bottomPaddingDp + 6f).coerceAtMost(120f))) })
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Color", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    swatches.forEach { col ->
                        Box(
                            Modifier.size(24.dp).clip(CircleShape).background(col)
                                .border(if (c.textColor == col) 2.dp else 0.dp, Color(0x99FFFFFF), CircleShape)
                                .clickable { onConfigChange(c.copy(textColor = col)) }
                        )
                    }
                }
            }
            CxToggleRow("Background box", c.hasBgBox) { onConfigChange(c.copy(hasBgBox = it)) }
            CxToggleRow("Bold", c.isBold) { onConfigChange(c.copy(isBold = it)) }
            CxToggleRow("Outline", c.hasStroke) { onConfigChange(c.copy(hasStroke = it)) }
            CxToggleRow("Shadow", c.hasShadow) { onConfigChange(c.copy(hasShadow = it)) }
            CxStepper("Sync", "${if (subSyncMs > 0) "+" else ""}${"%.1f".format(Locale.US, subSyncMs / 1000f)}s",
                { onAdjustSync(-100L) }, { onAdjustSync(100L) })
            if (subSyncMs != 0L) {
                Text(
                    "Reset sync", color = Color(0xCCFFFFFF), fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).clickable { onResetSync() }
                )
            }
        }
    }
}

@Composable
private fun QuickTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x14FFFFFF))
            .zenkaiFocus(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
        Text(
            text = label,
            color = Color(0xCCFFFFFF),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Adaptive settings popup tailored for every form factor:
 * - Portrait phone/tablet: full-width bottom sheet (max 520dp wide) with IME & nav bar padding
 * - Landscape compact phone: right-docked card that stays inside short screen heights & cutouts
 * - Tablet landscape / TV: spacious side panel with D-pad focus navigation
 */
@Composable
private fun PlayerPanel(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val deviceProfile = LocalZenkaiDeviceProfile.current
    val wide = cfg.screenWidthDp >= 560 && cfg.screenWidthDp > cfg.screenHeightDp
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ApplyCineDialogBlurAndInsets(blurRadiusPx = 26)
        val blurActive = rememberCrossWindowBlur()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { onDismiss() } }
        ) {
            val panelWidthMod = when {
                deviceProfile.isTv || (deviceProfile.isTablet && wide) -> Modifier.width(380.dp)
                wide -> Modifier.width((cfg.screenWidthDp * 0.48f).coerceIn(300f, 360f).dp)
                else -> Modifier.widthIn(max = 520.dp).fillMaxWidth()
            }
            val panelMaxH = when {
                deviceProfile.isTv || (deviceProfile.isTablet && wide) -> (cfg.screenHeightDp * 0.84f).dp
                wide -> (cfg.screenHeightDp * 0.88f).dp
                else -> (cfg.screenHeightDp * 0.72f).dp
            }
            AnimatedVisibility(
                visible = shown,
                modifier = Modifier
                    .align(if (wide) Alignment.BottomEnd else Alignment.BottomCenter)
                    .then(if (wide) Modifier.displayCutoutPadding() else Modifier)
                    .navigationBarsPadding()
                    .imePadding()
                    .then(
                        if (wide) {
                            val bottomPad = if (cfg.screenHeightDp >= 520) 64.dp else 12.dp
                            Modifier.padding(end = 14.dp, top = 12.dp, bottom = bottomPad)
                        } else {
                            Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        }
                    ),
                enter = fadeIn(tween(160)) + (if (wide) slideInHorizontally(tween(220)) { it / 8 } else slideInVertically(tween(240)) { it / 6 })
            ) {
                val shape = RoundedCornerShape(if (wide) 18.dp else 22.dp)
                Column(
                    modifier = panelWidthMod
                        .heightIn(max = panelMaxH)
                        .cineFrostedSurface(shape = shape, isBlurBehindActive = blurActive)
                        .focusGroup()
                        .pointerInput(Unit) { detectTapGestures { } },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!wide) {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .size(width = 36.dp, height = 4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0x40FFFFFF))
                        )
                    }
                    content()
                }
            }
        }
    }
}

@Composable
private fun SettingsItemRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String = "",
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .zenkaiFocus(shape = RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xCCFFFFFF),
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        color = Color(0x80FFFFFF),
                        fontSize = 11.5.sp
                    )
                }
            }
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = Color(0x80FFFFFF),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SubHeader(
    title: String,
    onBack: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(28.dp).zenkaiFocus(CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier.size(28.dp).zenkaiFocus(CircleShape)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun YtBottomLoadingBar(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ytLoadingSweep")
    val sweepFrac by infiniteTransition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweepFrac"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(Color.Black.copy(alpha = 0.45f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    val width = size.width
                    val lineLen = width * 0.42f
                    val startX = (width * sweepFrac) - (lineLen / 2f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                accentColor.copy(alpha = 0.65f),
                                accentColor,
                                accentColor.copy(alpha = 0.65f),
                                Color.Transparent
                            ),
                            startX = startX,
                            endX = startX + lineLen
                        )
                    )
                }
        )
    }
}

@Composable
private fun YtBottomProgressBar(
    playedFrac: Float,
    bufferedFrac: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(Color.White.copy(alpha = 0.18f))
    ) {
        if (bufferedFrac > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(bufferedFrac.coerceIn(0f, 1f))
                    .background(Color.White.copy(alpha = 0.38f))
            )
        }
        if (playedFrac > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(playedFrac.coerceIn(0f, 1f))
                    .background(accentColor)
            )
        }
    }
}

// ── Upscaler ──
enum class UpscaleLevel(
    val id: String, val label: String, val desc: String,
    val dn: Float, val sh: Float, val ln: Float
) {
    OFF("off", "Normal", "Original video, no processing", 0f, 0f, 0f),
    DENOISE("denoise", "Denoise", "Removes compression noise and blocking", .70f, .15f, 0f),
    MEDIUM("medium", "Medium", "Balanced clean-up and sharpening", .35f, .45f, 0f),
    HIGH("high", "High", "Crisper edges, stronger clean-up", .40f, .70f, .15f),
    ULTRA("ultra", "Ultra", "Max sharpness + line-art boost (heaviest)", .45f, 1f, .35f);

    companion object { fun from(id: String?) = entries.firstOrNull { it.id == id } ?: OFF }
}

// Edge-aware denoise (8-tap bilateral) -> AMD CAS sharpen -> anime line darken. Runs on GPU at screen res.
private const val AGSL = """
uniform shader src;
uniform float dn;
uniform float sh;
uniform float ln;
float3 T(float2 p){ return src.eval(p).rgb; }
float W(float3 a, float3 b){ float3 d=a-b; return 1.0/(1.0+dot(d,d)*90.0); }
half4 main(float2 p){
  float3 c=T(p);
  float3 n=T(p+float2(0,-1)), s=T(p+float2(0,1)), w=T(p+float2(-1,0)), e=T(p+float2(1,0));
  if(dn>0.0){
    float3 a=T(p+float2(-1,-1)), b=T(p+float2(1,-1)), d=T(p+float2(-1,1)), f=T(p+float2(1,1));
    float wn=W(n,c), ws=W(s,c), ww=W(w,c), we=W(e,c);
    float wa=W(a,c)*.7, wb=W(b,c)*.7, wd=W(d,c)*.7, wf=W(f,c)*.7;
    float3 acc=c+n*wn+s*ws+w*ww+e*we+a*wa+b*wb+d*wd+f*wf;
    c=mix(c, acc/(1.0+wn+ws+ww+we+wa+wb+wd+wf), dn);
    float k=dn*.5; n=mix(n,c,k); s=mix(s,c,k); w=mix(w,c,k); e=mix(e,c,k);
  }
  if(sh>0.0){
    float3 mn=min(min(min(n,s),min(w,e)),c);
    float3 mx=max(max(max(n,s),max(w,e)),c);
    float3 amp=sqrt(clamp(min(mn,1.0-mx)/(mx+0.0001),0.0,1.0));
    float3 wt=amp*(-1.0/mix(8.0,5.0,sh));
    c=(c+(n+s+w+e)*wt)/(1.0+4.0*wt);
  }
  if(ln>0.0){
    float3 L=float3(.299,.587,.114);
    c*=1.0-ln*clamp((dot((n+s+w+e)*.25,L)-dot(c,L))*4.0,0.0,0.5);
  }
  return half4(half3(clamp(c,0.0,1.0)),1.0);
}
"""

private var lastUpscalerLevel: UpscaleLevel? = null
private var lastUpscalerTarget: TextureView? = null

@OptIn(UnstableApi::class)
fun applyUpscaler(pv: PlayerView, level: UpscaleLevel) {
    if (Build.VERSION.SDK_INT < 33) return
    val v = (pv.videoSurfaceView as? TextureView) ?: findTextureView(pv) ?: return
    if (lastUpscalerLevel == level && lastUpscalerTarget == v) return // Capped: avoid redundant native allocations on each frame

    lastUpscalerLevel = level
    lastUpscalerTarget = v

    if (level == UpscaleLevel.OFF) {
        v.setRenderEffect(null)
        v.invalidate()
        return
    }

    try {
        val s = RuntimeShader(AGSL).apply {
            setFloatUniform("dn", level.dn)
            setFloatUniform("sh", level.sh)
            setFloatUniform("ln", level.ln)
        }
        v.setRenderEffect(RenderEffect.createRuntimeShaderEffect(s, "src"))
        v.invalidate()
    } catch (e: Throwable) {
        android.util.Log.e("Upscaler", "Failed to apply upscaler safely", e)
    }
}

private fun fixCaptionMojibake(text: String): String {
    if (!text.contains('â') && !text.contains('Ã')) return text
    val repaired = runCatching {
        val cp1252 = java.nio.charset.Charset.forName("windows-1252")
        val bytes = text.toByteArray(cp1252)
        val utf8 = String(bytes, Charsets.UTF_8)
        if (!utf8.contains('\uFFFD')) utf8 else text
    }.getOrDefault(text)
    return repaired
        .replace("â™ª", "♪")
        .replace("â™«", "♫")
        .replace("â€”", "—")
        .replace("â€“", "–")
        .replace("â€¦", "…")
        .replace("â€˜", "‘")
        .replace("â€™", "’")
        .replace("â€œ", "“")
        .replace("â€\u009D", "”")
}

@Composable
private fun CxAudioModal(
    audioTracks: List<AudioTrackInfo>,
    externalAudioTracks: List<CinePlayerAudioOption>,
    isDub: Boolean,
    hasDubAvailable: Boolean,
    serverName: String,
    onSelectAudio: (AudioTrackInfo) -> Unit,
    onSelectAudioTrack: (CinePlayerAudioOption) -> Unit,
    onSwitchAudioStream: ((Boolean) -> Unit)?,
    onOpenServers: () -> Unit,
    onDismiss: () -> Unit
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(Color(0xFF0E0E12))
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Audio Language", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    if (serverName.isNotBlank()) {
                        Text("Server: $serverName", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            if (onSwitchAudioStream != null && (hasDubAvailable || isDub)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(false to "Subbed (Original)", true to "Dubbed").forEach { (dubFlag, label) ->
                        val active = isDub == dubFlag
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) Color.White else Color(0xFF17171D))
                                .border(1.dp, if (active) Color.White else Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .clickable {
                                    onSwitchAudioStream(dubFlag)
                                    onDismiss()
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = if (active) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (audioTracks.isEmpty() && externalAudioTracks.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF16161C))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Only 1 default audio track on this server.",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "Try switching to ACDN, HDPlay4u, or HDHub4u for Hindi / Multi-Audio.",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 12.sp
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable { onOpenServers() }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text("Switch Server", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    audioTracks.forEach { tr ->
                        val langLabel = tr.label.ifBlank { tr.language.ifBlank { "Audio Track" } }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (tr.isSelected) Color.White.copy(alpha = 0.14f) else Color(0xFF16161C))
                                .border(
                                    1.dp,
                                    if (tr.isSelected) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onSelectAudio(tr)
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(langLabel, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                val subMeta = listOfNotNull(
                                    tr.language.takeIf { it.isNotBlank() && it != "und" }?.uppercase(),
                                    tr.channelCount.takeIf { it > 0 }?.let { "${it}ch" }
                                ).joinToString(" · ")
                                if (subMeta.isNotBlank()) {
                                    Text(subMeta, color = Color.White.copy(alpha = 0.55f), fontSize = 11.5.sp)
                                }
                            }
                            if (tr.isSelected) {
                                Icon(Icons.Default.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    externalAudioTracks.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (opt.isSelected) Color.White.copy(alpha = 0.14f) else Color(0xFF16161C))
                                .border(
                                    1.dp,
                                    if (opt.isSelected) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onSelectAudioTrack(opt)
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(opt.label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (opt.isSelected) {
                                Icon(Icons.Default.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            }
        }
    }
}
