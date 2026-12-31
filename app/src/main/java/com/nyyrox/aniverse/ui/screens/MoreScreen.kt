package com.nyyrox.aniverse.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nyyrox.aniverse.ui.components.*

private data class MoreFeatureItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
)

@Composable
fun MoreScreen(
    onNavigate: (String) -> Unit,
    bottomPadding: Dp = 100.dp,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isAdult = remember { com.nyyrox.aniverse.util.UserPreferences.isAdultCached(context) }
    val essentials = remember(isAdult) {
        buildList {
            add(MoreFeatureItem("music", "Musics", "Songs, anime OSTs & albums", icon = Icons.Default.MusicNote))
            add(MoreFeatureItem("wrapped", "Zenkai Wrapped", "Your year in anime, music & stats", icon = Icons.Default.AutoAwesome))
            add(MoreFeatureItem("live_tv", "Live Sports", "Live events & sports channels", icon = Icons.Default.LiveTv))
            add(MoreFeatureItem("shorts_tv", "Shorts TV", "Mini dramas, vertical player & filters", icon = Icons.Default.Slideshow))
            add(MoreFeatureItem("moviebox_hub", "MovieBox Catalog", "Sorts, language dubs & posters", icon = Icons.Default.MovieFilter))
            add(MoreFeatureItem("airing", "Schedule", "Weekly airing calendar", icon = Icons.Default.Schedule))
            add(MoreFeatureItem("party", "WatchTogether", "Sync rooms with friends", icon = Icons.Default.Groups))
            add(MoreFeatureItem("wallet", "Zenkai Wallet", "Coins, rewards & passes", icon = Icons.Default.AccountBalanceWallet))
        }
    }

    val navigation = listOf(
        MoreFeatureItem("browse", "Explore & Browse", "Genres, top charts & seasonal", icon = Icons.Default.Explore),
        MoreFeatureItem("zenka_ai", "Zenkai Chatbot", "Anime & episode AI companion", icon = Icons.Default.SmartToy),
        MoreFeatureItem("anime_battle", "Anime Battle", "Who would win? Pick 2–4 & vote", icon = Icons.Default.SportsMma),
        MoreFeatureItem("community", "Zenkai Hub", "Community threads & discussions", icon = Icons.Default.Forum),
        MoreFeatureItem("downloads", "Downloads", "Offline episodes & queue", icon = Icons.Default.Download),
        MoreFeatureItem("my_profile", "Profile", "Stats, badges & closet", icon = Icons.Default.Person),
        MoreFeatureItem("settings", "Settings", "Player, extensions & theme", icon = Icons.Default.Settings),
    )

    val byRoute = (essentials + navigation).associateBy { it.route }
    val featured = listOf("music", "wrapped", "live_tv", "shorts_tv")
    val library = listOf("downloads", "airing", "party", "wallet", "moviebox_hub")
    val social = listOf("zenka_ai", "anime_battle", "community", "my_profile", "settings")

    @Composable
    fun tile(route: String, modifier: Modifier) {
        val item = byRoute.getValue(route)
        ZkTile(item.icon, item.title, item.subtitle, modifier) { onNavigate(item.route) }
    }

    @Composable
    fun group(title: String, routes: List<String>, order: Int) {
        ZkSectionTitle(title, Modifier.zkEnter(order))
        ZkGroup(Modifier.zkEnter(order)) {
            routes.mapNotNull { byRoute[it] }.forEach { item ->
                ZkRow(item.icon, item.title, item.subtitle, onClick = { onNavigate(item.route) })
            }
        }
    }

    ZkScaffold(title = "More", bottomPadding = bottomPadding) {
        tile("browse", Modifier.fillMaxWidth().zkEnter(0))
        featured.chunked(2).forEachIndexed { index, pair ->
            Row(Modifier.fillMaxWidth().zkEnter(index + 1), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { tile(it, Modifier.weight(1f)) }
            }
        }
        group("Library & rooms", library, 3)
        group("You", social, 4)
    }
}
