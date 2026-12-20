package com.nyyrox.aniverse.ui2.search

import android.util.Log
import com.nyyrox.aniverse.ui2.home.Media

/**
 * STUB: Detail screens (Anime, Manga, Movies, Series, Novels) and Music playback
 * are not built yet in zenkai-2.0. All Search result taps route through this single function.
 */
fun navigate(item: SearchItem) {
    val route = when (item.media) {
        Media.ANIME -> "detail/anime/${item.id}?source=${item.sourceKey}"
        Media.MANGA -> "detail/manga/${item.id}?source=${item.sourceKey}"
        Media.MOVIES -> "detail/movie/${item.id}?source=${item.sourceKey}"
        Media.SERIES -> "detail/series/${item.id}?source=${item.sourceKey}"
        Media.NOVELS -> "detail/novel/${item.id}?source=${item.sourceKey}"
        Media.MUSIC -> "play/music/${item.id}?source=${item.sourceKey}"
    }
    Log.d("ZenkaiSearchNav", "STUB navigate -> $route (title=${item.title})")
}
