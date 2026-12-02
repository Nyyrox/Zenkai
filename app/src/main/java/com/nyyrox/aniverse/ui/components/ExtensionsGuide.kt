package com.nyyrox.aniverse.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.ui.theme.LocalIsDark

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExtensionsGuideSheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val c = LocalAppColors.current
    val isDark = LocalIsDark.current
    val accent = c.brand
    val cardColor = if (isDark) Color(0xFF14151E) else Color(0xFFF6F7FB)
    val borderColor = if (isDark) Color(0x20FFFFFF) else Color(0x16000000)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) Color(0xFF0B0C11) else Color(0xFFFFFFFF),
        contentColor = c.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ZenkaCharacterPortrait(
                    expression = ZenkaExpression.GUIDE,
                    accentColor = accent,
                    size = 76.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ZENKA'S EXTENSIONS GUIDE",
                        color = accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.1.sp
                    )
                    Text(
                        text = "Repos, Formats & Search",
                        color = c.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Add community repositories cleanly & search every source in one place.",
                        color = c.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close Guide", tint = c.textSecondary)
                }
            }

            GuideSectionCard(
                icon = Icons.Default.Public,
                title = "How to Find Repositories",
                body = "1. Open Plugins -> Repositories and tap 'Browse Community Repos (cs-repos)' to search verified public hubs.\n2. Type shortcodes right in Add Repository: 'phisher', 'csx', 'megarepo', 'cspr', 'indostream', or 'torrentio'.\n3. Paste any repo.json, plugins.json, Stremio /manifest.json, or .cs3/.js file URL.",
                accent = accent,
                cardColor = cardColor,
                borderColor = borderColor
            )

            GuideSectionCard(
                icon = Icons.Default.Search,
                title = "Where to Search Everything",
                body = "• Discover / Search Tab: Searches Anime, Movies, Series, Manga & Novels across built-in catalogs.\n• Browse -> Extensions Tab: Searches inside all installed CloudStream, Stremio & custom extensions at once.\n• Language Priority: Sources matching your Primary & Secondary languages appear first automatically.",
                accent = accent,
                cardColor = cardColor,
                borderColor = borderColor
            )

            GuideSectionCard(
                icon = Icons.Default.Extension,
                title = "Supported Extension Formats",
                body = "• CloudStream (.cs3 / repo.json): Regional & 4K Movies/Series/Anime/Live TV plugins.\n• Stremio HTTP Addons (manifest.json): Torrentio, MediaFusion, Comet & Kitsu catalogs.\n• Local QuickJS (.js) & M3U IPTV playlists: Custom Manga, Novel & Live TV streams.",
                accent = accent,
                cardColor = cardColor,
                borderColor = borderColor
            )

            GuideSectionCard(
                icon = Icons.Default.Terminal,
                title = "Quick Repo Shortcodes",
                body = "Enter any of these short names when adding a repository to auto-resolve the verified CDN feed:",
                accent = accent,
                cardColor = cardColor,
                borderColor = borderColor
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("phisher", "csx", "megarepo", "cspr", "torrentio", "mediafusion", "comet", "kitsu").forEach { code ->
                        Text(
                            text = code,
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            GuideSectionCard(
                icon = Icons.Default.Security,
                title = "Built-In Failover & Direct Decrypt",
                body = "Prefer Fast Direct Streams lets Zenkai extract clean MP4/HLS streams before embed fallbacks, while DoH bypasses ISP DNS blocks automatically.",
                accent = accent,
                cardColor = cardColor,
                borderColor = borderColor
            )

            val gotItInk = contrastOnAccent(accent)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent)
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Got It!",
                    color = gotItInk,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun GuideSectionCard(
    icon: ImageVector,
    title: String,
    body: String,
    accent: Color,
    cardColor: Color,
    borderColor: Color,
    extra: (@Composable () -> Unit)? = null
) {
    val c = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = title,
                color = c.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = body,
            color = c.textSecondary,
            fontSize = 12.5.sp,
            lineHeight = 18.sp
        )
        extra?.invoke()
    }
}
