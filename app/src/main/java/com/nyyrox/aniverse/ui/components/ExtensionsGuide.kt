package com.nyyrox.aniverse.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus

private val GuideObsidian = Color(0xFF09090B)
private val GuideSurface = Color(0xFF111114)
private val GuideBorder = Color(0x28FFFFFF)
private val GuideBorderSubtle = Color(0x16FFFFFF)
private val GuideMuted = Color(0xFF8E8E98)
private val GuideSilver = Color(0xFFD4D4DC)
private val GuideAccent = Color(0xFF7C6BFF)
private val GuideGreen = Color(0xFF34D399)
private val GuideAmber = Color(0xFFFBBF24)
private val GuideRed = Color(0xFFEF4444)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionsGuideSheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GuideObsidian,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = null,
        modifier = Modifier.fillMaxHeight(0.92f)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Extension, null, tint = GuideAccent, modifier = Modifier.size(22.dp))
                        Text("Extensions & Addons Guide", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.ArrowBack, "Close", tint = GuideMuted)
                    }
                }
            }

            item {
                Text(
                    "Zenkai supports 4 types of extensions to add more streaming sources across Movies, Series & Anime.",
                    fontSize = 13.5.sp,
                    color = GuideSilver,
                    lineHeight = 20.sp
                )
            }

            // Section 1: What Works
            item { GuideSection("What Works in Zenkai") }

            item {
                GuideCard(
                    icon = Icons.Default.LiveTv,
                    iconTint = GuideGreen,
                    title = "Stremio Streaming Addons",
                    subtitle = "Addons that have \"stream\" resource (HTTP / Debrid / Anime)",
                    body = buildAnnotatedString {
                        append("These addons provide actual video streams. When you open a movie, show, or anime episode, Zenkai:\n")
                        append("1. Resolves IMDb ID (tt...) & Anime IDs (kitsu:/mal:/anilist:) and queries ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) { append("/stream/{type}/{id}.json") }
                        append("\n2. Automatically searches the addon's catalog by title if it uses custom IDs (e.g. Public Domain Movies) and resolves streams.\n\n")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = GuideGreen)) { append("Working streaming addons:\n") }
                        append("• WebStreamr / AIOStreams / Nuvio Stremio — Direct HTTP streams\n")
                        append("• Public Domain Movies — Free classic films (auto catalog-matched)\n")
                        append("• Anime Kitsu / TMDB addons — Anime streams filtered cleanly into the Anime player\n")
                        append("• Torrentio / MediaFusion / Comet — Requires Real-Debrid / AllDebrid / TorBox configured in the addon URL for direct HTTP playback")
                    }
                )
            }

            item {
                GuideCard(
                    icon = Icons.Default.Extension,
                    iconTint = GuideGreen,
                    title = "CloudStream Plugins (.cs3 files)",
                    subtitle = "Real CloudStream DEX compatibility runtime",
                    body = buildAnnotatedString {
                        append("CloudStream .cs3 extension bundles load directly inside Zenkai's read-only DexClassLoader compatibility layer and auto-route their extracted links (HubCloud, GDFlix, VidHide, M3u8Helper) through Zenkai's extractors & DoH.\n\n")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) { append("How to add:\n") }
                        append("Sync any CloudStream plugins.json repo (CSX, Phisher98, MegaRepo) and tap Install in REPO CATALOG, or paste a direct .cs3 URL.")
                    }
                )
            }

            item {
                GuideCard(
                    icon = Icons.Default.AutoFixHigh,
                    iconTint = GuideAccent,
                    title = "JS Plugins (.js files)",
                    subtitle = "QuickJS sandboxed video & novel providers",
                    body = buildAnnotatedString {
                        append("JavaScript plugins run inside a sandboxed QuickJS engine (supporting TMDB/IMDb, AniList/MAL/Kitsu anime params, @types filtering, and search/load/getLinks fallback).\n\n")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) { append("How to add:\n") }
                        append("Paste the raw .js file URL into the addon URL field and tap Add.")
                    }
                )
            }

            item {
                GuideCard(
                    icon = Icons.Default.Search,
                    iconTint = Color.White,
                    title = "Plugin Repos (JSON catalogs)",
                    subtitle = "CloudStream-style repository indexes",
                    body = buildAnnotatedString {
                        append("Repository JSON files list many plugins at once. Zenkai supports:\n\n")
                        append("• CloudStream plugins.json repos\n")
                        append("• MegaRepo JSONs with nested repo lists\n")
                        append("• GitHub blob URLs (auto-converted to raw)\n")
                        append("• Stremio community addon lists\n\n")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) { append("After syncing, ") }
                        append("entries appear in REPO CATALOG. Tap any entry to install or enable it.")
                    }
                )
            }

            // Section 2: What Doesn't Work
            item { GuideSection("What Does NOT Work") }

            item {
                GuideCard(
                    icon = Icons.Default.Warning,
                    iconTint = GuideAmber,
                    title = "Metadata-Only Addons",
                    subtitle = "Cinemeta, TMDB Addon, Trakt catalogs, etc.",
                    body = buildAnnotatedString {
                        append("These addons only provide ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = GuideAmber)) { append("catalog & metadata") }
                        append(" (movie posters, descriptions, ratings) — they do NOT provide video streams.\n\n")
                        append("Zenkai already has its own TMDB/AniList metadata, so these addons won't add any streaming capability. If you install one, it will show ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = GuideRed)) { append("\"no streams\"") }
                        append(" when selected as a server.\n\n")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) { append("How to tell: ") }
                        append("If the addon description says \"Metadata-only\" or its resources only list catalog/meta (no \"stream\"), it won't work as a source.")
                    }
                )
            }

            // Section 3: How It Works
            item { GuideSection("How Zenkai Uses Addons") }

            item {
                GuideInfoCard(
                    step = "1",
                    title = "You pick a movie/show",
                    desc = "Zenkai knows its TMDB ID (e.g., 550 for Fight Club)"
                )
            }
            item {
                GuideInfoCard(
                    step = "2",
                    title = "TMDB → IMDb lookup",
                    desc = "Zenkai converts TMDB ID to IMDb ID (e.g., tt0137523) using TMDB API"
                )
            }
            item {
                GuideInfoCard(
                    step = "3",
                    title = "Query addon stream endpoint",
                    desc = "Sends GET to: {addon_url}/stream/movie/tt0137523.json"
                )
            }
            item {
                GuideInfoCard(
                    step = "4",
                    title = "Addon returns stream links",
                    desc = "Direct .mp4/.m3u8 URLs, torrent magnet links, or file-host URLs that Zenkai auto-extracts"
                )
            }
            item {
                GuideInfoCard(
                    step = "5",
                    title = "Play in CinePlayer",
                    desc = "Best quality stream is auto-selected with subtitles attached"
                )
            }

            // Section 4: Where to Find
            item { GuideSection("Where to Find Extensions") }

            item {
                GuideLinkCard(
                    title = "Stremio Addon Community",
                    url = "stremio-addons.netlify.app",
                    desc = "Official Stremio community addon catalog — look for addons tagged 'stream'"
                )
            }
            item {
                GuideLinkCard(
                    title = "Stremio Add-on List (GitHub)",
                    url = "github.com/danamag/stremio-addons-list",
                    desc = "Curated list of working Stremio addons with descriptions"
                )
            }
            item {
                GuideLinkCard(
                    title = "CloudStream Extension Repos",
                    url = "github.com/topics/cloudstream-extensions",
                    desc = "CloudStream-compatible plugins.json repos — many work with Zenkai's repo sync"
                )
            }
            item {
                GuideLinkCard(
                    title = "r/StremioAddons (Reddit)",
                    url = "reddit.com/r/StremioAddons",
                    desc = "Community discussions, addon recommendations, and setup guides"
                )
            }

            // Section 5: Quick Tips
            item { GuideSection("Quick Tips") }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GuideSurface)
                        .border(0.7.dp, GuideBorderSubtle, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GuideTip("💡", "Paste the addon's manifest.json URL — not the addon's website URL")
                    GuideTip("💡", "For Torrentio/Comet: configure on their website first, then paste the resulting manifest URL")
                    GuideTip("💡", "GitHub repo URLs are auto-converted: github.com/.../blob/... → raw URL")
                    GuideTip("💡", "MegaRepo JSONs with nested lists are recursively resolved (up to 3 levels deep)")
                    GuideTip("💡", "Stremio addons using Real-Debrid/AllDebrid need your API key in the addon URL")
                    GuideTip("⚠️", "If an addon returns 'no streams', it may not have that specific title — try another addon")
                    GuideTip("⚠️", "Addons requiring authentication tokens must include them in the manifest URL")
                }
            }

            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun GuideSection(title: String) {
    Text(
        text = title.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = GuideMuted,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun GuideCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    body: androidx.compose.ui.text.AnnotatedString
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GuideSurface)
            .border(0.7.dp, GuideBorderSubtle, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
            Column {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(subtitle, fontSize = 11.sp, color = GuideMuted)
            }
        }
        Text(body, fontSize = 12.5.sp, color = GuideSilver, lineHeight = 18.sp)
    }
}

@Composable
private fun GuideInfoCard(step: String, title: String, desc: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GuideSurface)
            .border(0.7.dp, GuideBorderSubtle, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(GuideAccent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Text(step, fontSize = 13.sp, fontWeight = FontWeight.Black, color = GuideAccent)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(desc, fontSize = 11.5.sp, color = GuideMuted, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun GuideLinkCard(title: String, url: String, desc: String) {
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GuideSurface)
            .border(0.7.dp, GuideBorderSubtle, RoundedCornerShape(10.dp))
            .zenkaiFocus(shape = RoundedCornerShape(10.dp))
            .clickable {
                val target = if (url.startsWith("http")) url else "https://$url"
                runCatching { uriHandler.openUri(target) }
            }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text("https://$url  (Tap to open)", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = GuideAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(desc, fontSize = 11.5.sp, color = GuideMuted, lineHeight = 16.sp)
    }
}

@Composable
private fun GuideTip(emoji: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(emoji, fontSize = 13.sp)
        Text(text, fontSize = 12.sp, color = GuideSilver, lineHeight = 17.sp, modifier = Modifier.weight(1f))
    }
}
