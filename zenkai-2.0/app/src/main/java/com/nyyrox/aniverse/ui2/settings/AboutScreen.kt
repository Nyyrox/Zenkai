package com.nyyrox.aniverse.ui2.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.BuildConfig
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.ui2.components.PillButton
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.SettingsRow
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val GITHUB_OWNER = "Nyyrox"
private const val GITHUB_REPO = "Zenkai"
private const val GITHUB_REPO_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"

@Immutable
private data class ContributorEntry(
    val login: String,
    val avatarUrl: String,
    val profileUrl: String,
)

@Immutable
private data class ReleaseCheckState(
    val status: String,
    val latestTag: String? = null,
    val releaseUrl: String? = null,
)

@Volatile
private var cachedContributors: List<ContributorEntry>? = null

@Volatile
private var cachedReleaseCheck: ReleaseCheckState? = null

private val FallbackContributors = listOf(
    ContributorEntry(
        login = GITHUB_OWNER,
        avatarUrl = "https://github.com/$GITHUB_OWNER.png?size=160",
        profileUrl = "https://github.com/$GITHUB_OWNER",
    ),
)

private suspend fun fetchZenkaiContributors(): List<ContributorEntry> {
    cachedContributors?.let { return it }
    return withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL("https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/contributors?per_page=20")
                .openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "zenkai-android")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching FallbackContributors
                val arr = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        if (obj.optString("type").equals("Bot", ignoreCase = true)) continue
                        val login = obj.optString("login").takeIf { it.isNotBlank() } ?: continue
                        add(
                            ContributorEntry(
                                login = login,
                                avatarUrl = obj.optString("avatar_url").ifBlank { "https://github.com/$login.png?size=160" },
                                profileUrl = obj.optString("html_url").ifBlank { "https://github.com/$login" },
                            ),
                        )
                    }
                }.ifEmpty { FallbackContributors }.also { cachedContributors = it }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(FallbackContributors)
    }
}

private suspend fun fetchLatestRelease(): ReleaseCheckState {
    cachedReleaseCheck?.let { return it }
    return withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL("https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest")
                .openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "zenkai-android")
            }
            try {
                if (conn.responseCode == 403 || conn.responseCode == 429) {
                    return@runCatching ReleaseCheckState("GitHub rate limit reached. Try later.")
                }
                if (conn.responseCode !in 200..299) {
                    return@runCatching ReleaseCheckState("Installed ${BuildConfig.VERSION_NAME} (check offline)")
                }
                val obj = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val tag = obj.optString("tag_name").takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME
                val htmlUrl = obj.optString("html_url").ifBlank { "$GITHUB_REPO_URL/releases" }
                val isSame = tag.removePrefix("v").equals(BuildConfig.VERSION_NAME.removePrefix("v"), ignoreCase = true)
                val msg = if (isSame) "Up to date ($tag)" else "Latest release: $tag"
                ReleaseCheckState(msg, latestTag = tag, releaseUrl = htmlUrl).also { cachedReleaseCheck = it }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(ReleaseCheckState("Offline — installed ${BuildConfig.VERSION_NAME}"))
    }
}

/**
 * Version card matching Mochy's ProfileScreen version block.
 */
@Composable
fun VersionCard(
    versionName: String = BuildConfig.VERSION_NAME,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(ZenkaiTokens.SettingsBubbleCornerRadius))
            .background(ZenkaiTokens.SettingsBubbleColor)
            .clickable {
                haptics?.play(HapticCue.TAP)
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(
            text = versionName.substringBefore("-"),
            color = Color.White.copy(alpha = 0.06f),
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 72.sp,
            letterSpacing = (-0.06).em,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
        Column(
            modifier = Modifier.align(Alignment.CenterStart),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.zenkai_logo),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "version",
                    color = ZenkaiTokens.TextSubtitle,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                )
            }
            Text(
                text = versionName,
                color = Color.White,
                fontFamily = ZenkaiInterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                letterSpacing = (-0.05).em,
            )
        }
    }
}

@Composable
fun SettingsAboutScreen(
    hasMiniPlayer: Boolean = false,
    onOpenSupport: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var contributors by remember { mutableStateOf(cachedContributors ?: FallbackContributors) }
    var releaseState by remember { mutableStateOf(cachedReleaseCheck ?: ReleaseCheckState("Checking GitHub releases...")) }

    LaunchedEffect(Unit) {
        contributors = fetchZenkaiContributors()
        releaseState = fetchLatestRelease()
    }

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 24.dp,
        ),
    ) {
        item(key = "about_hero") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 12.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(112.dp)) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.12f),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(ZenkaiTokens.SettingsBubbleColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.zenkai_logo),
                            contentDescription = "Zenkai",
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Zenkai",
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 36.sp,
                    letterSpacing = (-0.05).em,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}",
                    color = ZenkaiTokens.TextPrimaryCard,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
        }

        item(key = "actions_row") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            ) {
                PillButton(
                    text = "Support Zenkai",
                    onClick = onOpenSupport,
                    trailingIcon = Icons.Outlined.FavoriteBorder,
                )
                PillButton(
                    text = "Star on GitHub",
                    onClick = { openUrl(GITHUB_REPO_URL) },
                    trailingIcon = Icons.Outlined.StarOutline,
                )
            }
        }

        item(key = "release_status") {
            SettingsGroupLabel("Updates")
            SettingsRow(
                title = releaseState.status,
                subtitle = "Nyyrox/Zenkai · releases/latest",
                icon = Icons.Outlined.SystemUpdate,
                showChevron = releaseState.releaseUrl != null,
                onClick = { releaseState.releaseUrl?.let(openUrl) },
            )
            Spacer(Modifier.height(8.dp))
        }

        item(key = "lead_dev") {
            SettingsGroupLabel("Lead Developer")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp)
                    .clip(RoundedCornerShape(ZenkaiTokens.SettingsBubbleCornerRadius))
                    .background(ZenkaiTokens.SettingsBubbleColor)
                    .clickable { openUrl("https://github.com/$GITHUB_OWNER") }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = "https://github.com/$GITHUB_OWNER.png?size=160",
                    contentDescription = GITHUB_OWNER,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ZenkaiTokens.SettingsIconBgColor),
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = GITHUB_OWNER,
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                    Text(
                        text = "Creator & Maintainer",
                        color = ZenkaiTokens.TextSubtitle,
                        fontFamily = ZenkaiInterFontFamily,
                        fontSize = 12.sp,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        item(key = "contributors_hdr") {
            Spacer(Modifier.height(8.dp))
            SettingsGroupLabel("Contributors")
        }
        items(contributors.size, key = { "contrib_${contributors[it].login}" }) { idx ->
            val c = contributors[idx]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { openUrl(c.profileUrl) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = c.avatarUrl,
                    contentDescription = c.login,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ZenkaiTokens.SettingsIconBgColor),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = c.login,
                    color = ZenkaiTokens.TextPrimaryCard,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        item(key = "credits") {
            Spacer(Modifier.height(10.dp))
            SettingsGroupLabel("Credits & Licenses")
            SettingsRow(
                title = "UI inspired by Mochy Music by realidkroo",
                subtitle = "Monochrome design tokens, motion springs, and frosted chrome",
                icon = Icons.Outlined.Info,
                showChevron = false,
                onClick = {},
            )
            SettingsRow(
                title = "InnerTubeX · AniList · TMDB · Haze · Coil",
                subtitle = "Open-source libraries and metadata APIs",
                icon = Icons.Outlined.Info,
                showChevron = false,
                onClick = {},
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SettingsAboutScreenPreview() {
    ZenkaiTheme {
        SettingsAboutScreen()
    }
}
