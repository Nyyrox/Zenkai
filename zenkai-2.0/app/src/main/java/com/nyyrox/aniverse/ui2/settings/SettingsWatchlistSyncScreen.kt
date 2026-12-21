package com.nyyrox.aniverse.ui2.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.library.WatchStatus
import com.nyyrox.aniverse.ui2.library.WatchlistStore
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Direct public username import for AniList & MyAnimeList into local Library.
 * Zero OAuth login or redirect URI required.
 */
@Composable
fun SettingsWatchlistSyncScreen(
    hasMiniPlayer: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var anilistUser by remember { mutableStateOf("") }
    var malUser by remember { mutableStateOf("") }
    var syncing by remember { mutableStateOf<String?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val client = remember {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    val importAniList: () -> Unit = {
        val uname = anilistUser.trim()
        if (uname.isNotEmpty() && syncing == null) {
            syncing = "anilist"
            statusMsg = null
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val query = """
                            query (${'$'}name: String) {
                              MediaListCollection(userName: ${'$'}name, type: ANIME) {
                                lists {
                                  status
                                  entries {
                                    media {
                                      id
                                      title { english romaji }
                                      coverImage { large }
                                      format
                                      seasonYear
                                    }
                                  }
                                }
                              }
                            }
                        """.trimIndent()
                        val body = JSONObject()
                            .put("query", query)
                            .put("variables", JSONObject().put("name", uname))
                            .toString()
                            .toRequestBody("application/json; charset=utf-8".toMediaType())
                        val req = Request.Builder()
                            .url("https://graphql.anilist.co")
                            .post(body)
                            .header("Content-Type", "application/json")
                            .header("Accept", "application/json")
                            .build()
                        val raw = client.newCall(req).execute().use { r ->
                            if (!r.isSuccessful) error("AniList HTTP ${r.code}")
                            r.body?.string().orEmpty()
                        }
                        val lists = JSONObject(raw)
                            .optJSONObject("data")
                            ?.optJSONObject("MediaListCollection")
                            ?.optJSONArray("lists") ?: error("No public AniList lists found")
                        var count = 0
                        for (i in 0 until lists.length()) {
                            val lst = lists.optJSONObject(i) ?: continue
                            val st = when (lst.optString("status").uppercase()) {
                                "CURRENT" -> WatchStatus.WATCHING
                                "COMPLETED" -> WatchStatus.COMPLETED
                                "PAUSED" -> WatchStatus.ON_HOLD
                                "DROPPED" -> WatchStatus.DROPPED
                                else -> WatchStatus.PLAN_TO_WATCH
                            }
                            val entries = lst.optJSONArray("entries") ?: continue
                            for (j in 0 until entries.length()) {
                                val m = entries.optJSONObject(j)?.optJSONObject("media") ?: continue
                                val id = m.optInt("id", 0)
                                val titleObj = m.optJSONObject("title")
                                val title = titleObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                                    ?: titleObj?.optString("romaji")?.takeIf { it.isNotBlank() } ?: continue
                                val cover = m.optJSONObject("coverImage")?.optString("large")?.takeIf { it.isNotBlank() }
                                val sub = listOfNotNull(
                                    m.optString("format").takeIf { it.isNotBlank() && it != "null" },
                                    m.optInt("seasonYear", 0).takeIf { it > 0 }?.toString(),
                                ).joinToString(" · ")
                                if (id > 0) {
                                    WatchlistStore.setStatus(ctx, id.toString(), Media.ANIME, title, sub, cover, st)
                                    count++
                                }
                            }
                        }
                        count
                    }
                }
                syncing = null
                res.onSuccess { n ->
                    statusMsg = "Imported $n anime from AniList ($uname)"
                    Toast.makeText(ctx, statusMsg, Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    statusMsg = "AniList error: ${err.message}"
                }
            }
        }
    }

    val importMal: () -> Unit = {
        val uname = malUser.trim()
        if (uname.isNotEmpty() && syncing == null) {
            syncing = "mal"
            statusMsg = null
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val req = Request.Builder()
                            .url("https://myanimelist.net/animelist/$uname/load.json?offset=0&status=7")
                            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                            .build()
                        val raw = client.newCall(req).execute().use { r ->
                            if (!r.isSuccessful) error("MAL HTTP ${r.code}")
                            r.body?.string().orEmpty()
                        }
                        val arr = JSONArray(raw)
                        var count = 0
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optInt("anime_id", 0)
                            val title = obj.optString("anime_title").takeIf { it.isNotBlank() } ?: continue
                            val cover = obj.optString("anime_image_path").takeIf { it.isNotBlank() }
                            val st = when (obj.optInt("status", 6)) {
                                1 -> WatchStatus.WATCHING
                                2 -> WatchStatus.COMPLETED
                                3 -> WatchStatus.ON_HOLD
                                4 -> WatchStatus.DROPPED
                                else -> WatchStatus.PLAN_TO_WATCH
                            }
                            if (id > 0) {
                                WatchlistStore.setStatus(ctx, "mal_$id", Media.ANIME, title, "MAL", cover, st)
                                count++
                            }
                        }
                        count
                    }
                }
                syncing = null
                res.onSuccess { n ->
                    statusMsg = "Imported $n anime from MAL ($uname)"
                    Toast.makeText(ctx, statusMsg, Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    statusMsg = "MAL error: ${err.message}"
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = ZenkaiTokens.ScreenSidePadding,
            end = ZenkaiTokens.ScreenSidePadding,
            top = 8.dp,
            bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SettingsGroupLabel("Direct Import (No Login Needed)")
            Text(
                text = "Enter your public AniList or MyAnimeList username to import your watchlist directly into Zenkai Library.",
                color = ZenkaiTokens.TextSubtitle,
                fontFamily = ZenkaiInterFontFamily,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AniList", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                OutlinedTextField(
                    value = anilistUser,
                    onValueChange = { anilistUser = it },
                    singleLine = true,
                    placeholder = { Text("AniList username", color = Color.White.copy(alpha = 0.4f)) },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = importAniList,
                    enabled = syncing == null && anilistUser.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (syncing == "anilist") CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    else Text("Import from AniList", fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("MyAnimeList", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                OutlinedTextField(
                    value = malUser,
                    onValueChange = { malUser = it },
                    singleLine = true,
                    placeholder = { Text("MAL username", color = Color.White.copy(alpha = 0.4f)) },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = importMal,
                    enabled = syncing == null && malUser.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (syncing == "mal") CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    else Text("Import from MyAnimeList", fontWeight = FontWeight.Bold)
                }
            }
        }
        if (statusMsg != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(statusMsg.orEmpty(), color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                }
            }
        }
    }
}
