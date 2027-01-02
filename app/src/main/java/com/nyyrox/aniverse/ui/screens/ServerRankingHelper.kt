package com.nyyrox.aniverse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.movie.MovieServerOption
import com.nyyrox.aniverse.data.movie.MovieStreamResult

enum class ServerSortMode(val label: String) {
    QUALITY("Quality"),
    BUFFER("Buffer")
}

data class RankedMovieServer(
    val rank: Int,
    val option: MovieServerOption,
    val result: MovieStreamResult?,
    val bestResolution: Int,
    val qualityLabel: String,
    val latencyMs: Long?,
    val audioLanguages: List<String>,
    val isProbing: Boolean,
    val isVerified: Boolean
)

private val KNOWN_AUDIO_PATTERNS = listOf(
    "Hindi" to Regex("""(?i)\b(hindi|hin|bollywood)\b"""),
    "English" to Regex("""(?i)\b(english|eng|hollywood)\b"""),
    "Multi-Audio" to Regex("""(?i)\b(multi[\s_-]*audio|dual[\s_-]*audio)\b"""),
    "Tamil" to Regex("""(?i)\b(tamil|tam)\b"""),
    "Telugu" to Regex("""(?i)\b(telugu|tel)\b"""),
    "Japanese" to Regex("""(?i)\b(japanese|jpn|jap)\b"""),
    "Korean" to Regex("""(?i)\b(korean|kor)\b"""),
    "Spanish" to Regex("""(?i)\b(spanish|esp|latino)\b"""),
    "French" to Regex("""(?i)\b(french|fra)\b"""),
    "German" to Regex("""(?i)\b(german|ger|deu)\b""")
)

val POPULAR_AUDIO_LANGUAGES = listOf(
    "Hindi", "English", "Tamil", "Telugu", "Japanese", "Korean", "Spanish", "French", "German", "Multi-Audio"
)

fun serverMatchesAudioLanguage(langs: List<String>, audioFilter: String?): Boolean {
    if (audioFilter.isNullOrBlank()) return true
    if (langs.any { it.equals(audioFilter, ignoreCase = true) }) return true
    // Dual Audio / Multi-Audio servers are included when filtering by a specific voice language
    return !audioFilter.equals("Multi-Audio", ignoreCase = true) &&
        langs.any { it.equals("Multi-Audio", ignoreCase = true) }
}

fun extractBestResolution(res: MovieStreamResult?): Int {
    if (res == null || !res.success) return 0
    var best = parseResInt(res.quality)
    res.streams.forEach { link ->
        val rNum = link.resolutionNum ?: 0
        if (rNum > best) best = rNum
        val lRes = parseResInt(link.quality)
        if (lRes > best) best = lRes
    }
    return if (best > 0) best else 1080
}

private fun parseResInt(raw: String): Int {
    val s = raw.lowercase()
    return when {
        "2160" in s || "4k" in s -> 2160
        "1440" in s || "2k" in s -> 1440
        "1080" in s -> 1080
        "720" in s -> 720
        "480" in s -> 480
        "360" in s -> 360
        else -> 0
    }
}

fun extractServerAudioLanguages(option: MovieServerOption, res: MovieStreamResult?): List<String> {
    val textPool = buildString {
        append(option.label).append(' ')
        option.tags.forEach { append(it).append(' ') }
        if (res != null) {
            append(res.server).append(' ')
            res.dubs.forEach { append(it.label).append(' ') }
            res.streams.forEach {
                append(it.quality).append(' ').append(it.downloadFileName.orEmpty()).append(' ')
            }
        }
    }
    val found = mutableListOf<String>()
    for ((lang, rx) in KNOWN_AUDIO_PATTERNS) {
        if (rx.containsMatchIn(textPool)) found += lang
    }
    if (found.isEmpty() && res?.success == true) {
        found += "English"
    }
    return found.distinct()
}

fun buildRankedServers(
    servers: List<MovieServerOption>,
    probedStreams: Map<String, MovieStreamResult>,
    verifiedIds: Set<String>,
    probingIds: Set<String>,
    latenciesMs: Map<String, Long>,
    sortMode: ServerSortMode,
    audioFilter: String?
): List<RankedMovieServer> {
    val raw = servers.map { opt ->
        val res = probedStreams[opt.id]
        val verified = opt.id in verifiedIds || (res?.success == true && res.streamUrl.isNotBlank())
        val probing = !verified && (opt.id in probingIds)
        val bestRes = if (verified) extractBestResolution(res) else 0
        val qLabel = when {
            bestRes >= 2160 -> "4K"
            bestRes > 0 -> "${bestRes}p"
            else -> ""
        }
        val langs = extractServerAudioLanguages(opt, res)
        RankedMovieServer(
            rank = 0,
            option = opt,
            result = res,
            bestResolution = bestRes,
            qualityLabel = qLabel,
            latencyMs = latenciesMs[opt.id],
            audioLanguages = langs,
            isProbing = probing,
            isVerified = verified
        )
    }.filter { item ->
        serverMatchesAudioLanguage(item.audioLanguages, audioFilter)
    }

    val sorted = raw.sortedWith { a, b ->
        // Verified servers always rank above unverified/scanning ones
        if (a.isVerified != b.isVerified) return@sortedWith if (a.isVerified) -1 else 1
        if (a.isVerified && b.isVerified) {
            when (sortMode) {
                ServerSortMode.QUALITY -> {
                    val qCmp = b.bestResolution.compareTo(a.bestResolution)
                    if (qCmp != 0) return@sortedWith qCmp
                    (a.latencyMs ?: Long.MAX_VALUE).compareTo(b.latencyMs ?: Long.MAX_VALUE)
                }
                ServerSortMode.BUFFER -> {
                    val lCmp = (a.latencyMs ?: Long.MAX_VALUE).compareTo(b.latencyMs ?: Long.MAX_VALUE)
                    if (lCmp != 0) return@sortedWith lCmp
                    b.bestResolution.compareTo(a.bestResolution)
                }
            }
        } else {
            // While scanning: probing servers above idle/failed ones
            if (a.isProbing != b.isProbing) if (a.isProbing) -1 else 1 else 0
        }
    }

    return sorted.mapIndexed { idx, item -> item.copy(rank = idx + 1) }
}

@Composable
fun SmartServerPanel(
    allServers: List<MovieServerOption>,
    selectedServerId: String,
    probedStreams: Map<String, MovieStreamResult>,
    verifiedIds: Set<String>,
    probingIds: Set<String>,
    latenciesMs: Map<String, Long>,
    sortMode: ServerSortMode,
    onSortModeChange: (ServerSortMode) -> Unit,
    selectedAudioFilter: String?,
    onAudioFilterChange: (String?) -> Unit,
    onSelectServer: (String) -> Unit
) {
    var showAllDropdown by remember { mutableStateOf(false) }

    val allRanked = remember(allServers, probedStreams, verifiedIds, probingIds, latenciesMs, sortMode) {
        buildRankedServers(allServers, probedStreams, verifiedIds, probingIds, latenciesMs, sortMode, null)
    }

    // Count available servers per voice/audio language (including Multi-Audio servers)
    val audioCounts = remember(allRanked) {
        val verified = allRanked.filter { it.isVerified }
        POPULAR_AUDIO_LANGUAGES.mapNotNull { lang ->
            val cnt = verified.count { serverMatchesAudioLanguage(it.audioLanguages, lang) }
            if (cnt > 0) lang to cnt else null
        }.sortedByDescending { it.second }
    }

    val filteredRanked = remember(allRanked, selectedAudioFilter) {
        if (selectedAudioFilter == null) allRanked
        else allRanked.filter { item ->
            serverMatchesAudioLanguage(item.audioLanguages, selectedAudioFilter)
        }.mapIndexed { i, item -> item.copy(rank = i + 1) }
    }

    val previewCount = 4
    val visibleItems = if (showAllDropdown) filteredRanked else filteredRanked.take(previewCount)
    val hiddenCount = (filteredRanked.size - previewCount).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF141416))
            .border(1.dp, Color(0xFF26262A), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + Sort Toggle (Quality / Buffer)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Sources (${verifiedIds.size}/${allServers.size})",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                if (probingIds.isNotEmpty()) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        strokeWidth = 1.5.dp,
                        color = Color.White
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFF1E1E22))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ServerSortMode.entries.forEach { mode ->
                    val sel = sortMode == mode
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (sel) Color.White else Color.Transparent)
                            .clickable { onSortModeChange(mode) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = mode.label,
                            color = if (sel) Color.Black else Color(0xFF9A9AA0),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Voice / Audio Language Filter Chips (e.g. Hindi · 3, English · 5)
        if (audioCounts.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val allSel = selectedAudioFilter == null
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (allSel) Color.White else Color(0xFF1E1E22))
                        .clickable { onAudioFilterChange(null) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "All (${allRanked.size})",
                        color = if (allSel) Color.Black else Color(0xFFD0D0D6),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                audioCounts.forEach { (lang, count) ->
                    val sel = selectedAudioFilter.equals(lang, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (sel) Color.White else Color(0xFF1E1E22))
                            .clickable { onAudioFilterChange(if (sel) null else lang) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "$lang · $count ${if (count == 1) "server" else "servers"}",
                            color = if (sel) Color.Black else Color(0xFFD0D0D6),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Ranked Server List (#1, #2, #3...)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            visibleItems.forEach { item ->
                val isSel = item.option.id == selectedServerId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSel) Color.White.copy(alpha = 0.14f) else Color(0xFF1A1A1E))
                        .border(
                            1.dp,
                            if (isSel) Color.White.copy(alpha = 0.7f) else Color.Transparent,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectServer(item.option.id) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "#${item.rank}",
                        color = if (item.isVerified) Color.White else Color(0xFF6B6B73),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = item.option.label,
                        color = if (isSel || item.isVerified) Color.White else Color(0xFF9A9AA0),
                        fontSize = 12.5.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.qualityLabel.isNotBlank()) {
                        Text(
                            text = item.qualityLabel,
                            color = Color.Black,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (item.latencyMs != null) {
                        Text(
                            text = "${item.latencyMs}ms",
                            color = Color(0xFF9A9AA0),
                            fontSize = 10.5.sp
                        )
                    }
                    when {
                        item.isProbing -> CircularProgressIndicator(
                            modifier = Modifier.size(11.dp),
                            strokeWidth = 1.5.dp,
                            color = Color.White
                        )
                        item.isVerified -> Box(
                            modifier = Modifier.size(7.dp).clip(CircleShape).background(Color.White)
                        )
                        else -> Box(
                            modifier = Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF55555C))
                        )
                    }
                }
            }
        }

        // More Servers Dropdown Toggle
        if (hiddenCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1E1E22))
                    .clickable { showAllDropdown = !showAllDropdown }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showAllDropdown) "Show Less" else "More Servers ($hiddenCount)",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = if (showAllDropdown) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun CineRankedServerSection(
    availableServers: List<com.nyyrox.aniverse.data.extractor.StreamServerOption>,
    serverName: String,
    currentStreamUrl: String,
    isPartyGuest: Boolean,
    accentColor: Color,
    onToggleAutoServer: (Boolean) -> Unit,
    onSelectServer: (com.nyyrox.aniverse.data.extractor.StreamServerOption) -> Unit,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var cineSortBuffer by remember { mutableStateOf(false) }
    var cineAudioFilter by remember { mutableStateOf<String?>(null) }
    val verifiedServers = availableServers.filter { it.isVerified }
    val langCounts = remember(verifiedServers) {
        POPULAR_AUDIO_LANGUAGES.mapNotNull { lang ->
            val c = verifiedServers.count { serverMatchesAudioLanguage(it.audioLanguages, lang) }
            if (c > 0) lang to c else null
        }.sortedByDescending { it.second }
    }
    val sortedServers = remember(availableServers, cineSortBuffer, cineAudioFilter) {
        availableServers
            .filter { serverMatchesAudioLanguage(it.audioLanguages, cineAudioFilter) }
            .sortedWith { a, b ->
                if (a.isVerified != b.isVerified) return@sortedWith if (a.isVerified) -1 else 1
                if (a.isVerified && b.isVerified) {
                    if (cineSortBuffer) {
                        val lCmp = (a.latencyMs ?: Long.MAX_VALUE).compareTo(b.latencyMs ?: Long.MAX_VALUE)
                        if (lCmp != 0) lCmp else b.bestResolution.compareTo(a.bestResolution)
                    } else {
                        val qCmp = b.bestResolution.compareTo(a.bestResolution)
                        if (qCmp != 0) qCmp else (a.latencyMs ?: Long.MAX_VALUE).compareTo(b.latencyMs ?: Long.MAX_VALUE)
                    }
                } else 0
            }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(false to "Quality", true to "Buffer").forEach { (isBuf, lbl) ->
            val sel = cineSortBuffer == isBuf
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (sel) Color.White else Color(0xFF1E1E22))
                    .clickable { cineSortBuffer = isBuf }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(lbl, color = if (sel) Color.Black else Color(0xFF9A9AA0), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (langCounts.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (cineAudioFilter == null) Color.White else Color(0xFF1E1E22))
                    .clickable { cineAudioFilter = null }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text("All", color = if (cineAudioFilter == null) Color.Black else Color(0xFFD0D0D6), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            langCounts.forEach { (lang, cnt) ->
                val sel = cineAudioFilter.equals(lang, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (sel) Color.White else Color(0xFF1E1E22))
                        .clickable { cineAudioFilter = if (sel) null else lang }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("$lang · $cnt", color = if (sel) Color.Black else Color(0xFFD0D0D6), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    sortedServers.forEachIndexed { idx, srv ->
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#${idx + 1}",
                color = if (srv.isVerified) accentColor else Color(0xFF64748B),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = srv.serverName,
                    color = if (isSelected) accentColor else Color.White,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subText = buildString {
                    if (srv.qualityLabel.isNotBlank()) append(srv.qualityLabel)
                    if (srv.latencyMs != null) {
                        if (isNotEmpty()) append(" · ")
                        append("${srv.latencyMs}ms")
                    }
                    if (isEmpty()) append(if (srv.isHls) "HLS, low latency" else "Direct")
                }
                Text(
                    text = subText,
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }
            if (srv.isProbing) {
                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp, color = Color.White)
            } else if (isSelected) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accentColor))
            } else if (srv.isVerified) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color.White))
            }
        }
    }
}

@Composable
fun CineVoiceLanguageFilterSection(
    availableServers: List<com.nyyrox.aniverse.data.extractor.StreamServerOption>,
    serverName: String,
    isPartyGuest: Boolean,
    onSelectServer: (com.nyyrox.aniverse.data.extractor.StreamServerOption) -> Unit,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedVoiceLang by remember { mutableStateOf<String?>(null) }
    var voiceSortByBuffer by remember { mutableStateOf(false) }
    val verifiedAudioServers = availableServers.filter { it.isVerified }
    val popularCounts = remember(verifiedAudioServers) {
        POPULAR_AUDIO_LANGUAGES.map { lang ->
            lang to verifiedAudioServers.count { serverMatchesAudioLanguage(it.audioLanguages, lang) }
        }.filter { it.second > 0 }
    }
    if (popularCounts.isEmpty()) return
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "VOICE LANGUAGES",
            color = Color(0xFF94A3B8),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(false to "Quality", true to "Buffer").forEach { (isBuf, lbl) ->
                val sel = voiceSortByBuffer == isBuf
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (sel) Color.White else Color(0xFF1E1E22))
                        .clickable { voiceSortByBuffer = isBuf }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(lbl, color = if (sel) Color.Black else Color(0xFF9A9AA0), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        popularCounts.forEach { (lang, count) ->
            val sel = selectedVoiceLang.equals(lang, ignoreCase = true)
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (sel) Color.White else Color(0xFF1C1C1F))
                    .clickable { selectedVoiceLang = if (sel) null else lang }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "$lang · $count ${if (count == 1) "server" else "servers"}",
                    color = if (sel) Color.Black else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
    if (selectedVoiceLang != null) {
        val matchingServers = remember(availableServers, selectedVoiceLang, voiceSortByBuffer) {
            availableServers
                .filter { it.isVerified && serverMatchesAudioLanguage(it.audioLanguages, selectedVoiceLang) }
                .sortedWith { a, b ->
                    if (voiceSortByBuffer) {
                        val lCmp = (a.latencyMs ?: Long.MAX_VALUE).compareTo(b.latencyMs ?: Long.MAX_VALUE)
                        if (lCmp != 0) lCmp else b.bestResolution.compareTo(a.bestResolution)
                    } else {
                        val qCmp = b.bestResolution.compareTo(a.bestResolution)
                        if (qCmp != 0) qCmp else (a.latencyMs ?: Long.MAX_VALUE).compareTo(b.latencyMs ?: Long.MAX_VALUE)
                    }
                }
        }
        matchingServers.forEachIndexed { idx, srv ->
            val isSel = serverName.equals(srv.serverName, ignoreCase = true)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSel) Color(0xFF232326) else Color(0xFF1C1C1F))
                    .clickable {
                        if (isPartyGuest) {
                            android.widget.Toast.makeText(context, "Server is controlled by party host", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            onSelectServer(srv)
                            onDismiss()
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#${idx + 1}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(srv.serverName, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (srv.qualityLabel.isNotBlank()) {
                    Text(srv.qualityLabel, color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color.White).padding(horizontal = 5.dp, vertical = 1.dp))
                }
                if (srv.latencyMs != null) {
                    Text("${srv.latencyMs}ms", color = Color(0xFF9A9AA0), fontSize = 10.sp)
                }
            }
        }
    }
}
