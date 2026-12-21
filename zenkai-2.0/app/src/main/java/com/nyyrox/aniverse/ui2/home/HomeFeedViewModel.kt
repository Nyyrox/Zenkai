package com.nyyrox.aniverse.ui2.home

import android.app.Application
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.asDrawable
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class HeroWashColors(
    val dominant: Color = ZenkaiTokens.DefaultCoverColor,
    val gradientTop: Color = ZenkaiTokens.GradientFallbackTop,
    val gradientBottom: Color = ZenkaiTokens.GradientFallbackBottom,
)

class HomeFeedViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = HomeFeedRepository()
    private val imageLoader = ImageLoader(application.applicationContext)
    private val paletteCache = ConcurrentHashMap<String, HeroWashColors>()
    private val enrichedHeroCache = ConcurrentHashMap<String, HomeHeroItem>()

    private val _sections = MutableStateFlow<Map<String, HomeSectionState>>(emptyMap())
    val sections: StateFlow<Map<String, HomeSectionState>> = _sections.asStateFlow()

    private val _heroItems = MutableStateFlow<List<HomeHeroItem>>(emptyList())
    val heroItems: StateFlow<List<HomeHeroItem>> = _heroItems.asStateFlow()

    private val _showcaseItems = MutableStateFlow<List<SearchItem>>(emptyList())
    val showcaseItems: StateFlow<List<SearchItem>> = _showcaseItems.asStateFlow()

    private val _heroWash = MutableStateFlow(HeroWashColors())
    val heroWash: StateFlow<HeroWashColors> = _heroWash.asStateFlow()

    private val loadedKeys = mutableSetOf<String>()
    private var lastHeroMediaKey: List<Media> = emptyList()

    fun ensureLoaded(followedMedia: List<Media>, activeSections: List<Section>) {
        val toLoad = activeSections.filter { sec ->
            sec.kind != SectionKind.CONTINUE && sec.kind != SectionKind.HUB && sec.id !in loadedKeys
        }
        if (toLoad.isNotEmpty()) {
            val initial = _sections.value.toMutableMap()
            toLoad.forEach { sec ->
                loadedKeys.add(sec.id)
                initial[sec.id] = HomeSectionState.Loading
            }
            _sections.value = initial

            toLoad.forEach { sec ->
                viewModelScope.launch {
                    val next = try {
                        HomeSectionState.Data(repository.loadSection(sec))
                    } catch (_: Throwable) {
                        HomeSectionState.Error
                    }
                    _sections.value = _sections.value + (sec.id to next)
                    rebuildHeroes(followedMedia)
                }
            }
        } else if (lastHeroMediaKey != followedMedia) {
            rebuildHeroes(followedMedia)
        }
    }

    fun onHeroPageSettled(hero: HomeHeroItem?) {
        hero?.imageUrl?.let { extractWash(it) }
    }

    fun retrySection(followedMedia: List<Media>, section: Section) {
        _sections.value = _sections.value + (section.id to HomeSectionState.Loading)
        viewModelScope.launch {
            val next = try {
                HomeSectionState.Data(repository.loadSection(section))
            } catch (_: Throwable) {
                HomeSectionState.Error
            }
            _sections.value = _sections.value + (section.id to next)
            rebuildHeroes(followedMedia)
        }
    }

    fun trendingForSearch(): List<SearchItem> =
        _sections.value.values
            .filterIsInstance<HomeSectionState.Data>()
            .flatMap { it.items.take(4) }
            .take(10)

    private fun rebuildHeroes(followedMedia: List<Media>) {
        lastHeroMediaKey = followedMedia
        val perMedia = if (followedMedia.size == 1) 6 else 2
        val candidates = followedMedia.flatMap { media ->
            val secId = "trending_${media.name.lowercase()}"
            val data = (_sections.value[secId] as? HomeSectionState.Data)?.items.orEmpty()
            data.take(perMedia)
        }.take(6)

        if (candidates.isEmpty()) {
            _heroItems.value = emptyList()
            return
        }

        // Immediately publish quick items, then enrich with TMDB backdrop + PNG logo
        _heroItems.value = candidates.map { item ->
            enrichedHeroCache["${item.media.name}:${item.id}"] ?: HomeHeroItem(
                id = item.id,
                media = item.media,
                title = item.title,
                subtitle = item.subtitle,
                imageUrl = item.imageUrl,
                sourceKey = item.sourceKey,
            )
        }
        _heroItems.value.firstOrNull()?.imageUrl?.let { extractWash(it) }

        viewModelScope.launch {
            val enriched = candidates.map { item ->
                async {
                    val key = "${item.media.name}:${item.id}"
                    enrichedHeroCache[key] ?: repository.enrichHero(item).also {
                        enrichedHeroCache[key] = it
                    }
                }
            }.awaitAll()
            if (lastHeroMediaKey == followedMedia) {
                _heroItems.value = enriched
                _showcaseItems.value = enriched.map { h ->
                    SearchItem(
                        id = h.id,
                        media = h.media,
                        title = h.title,
                        subtitle = h.subtitle,
                        imageUrl = h.imageUrl,
                        sourceKey = h.sourceKey,
                    )
                }
                enriched.firstOrNull()?.imageUrl?.let { extractWash(it) }
            }
        }
    }

    private fun extractWash(url: String) {
        paletteCache[url]?.let {
            _heroWash.value = it
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val colors = runCatching {
                val req = ImageRequest.Builder(getApplication())
                    .data(url)
                    .allowHardware(false)
                    .size(160)
                    .build()
                val res = imageLoader.execute(req)
                val drawable = res.image?.asDrawable(getApplication<Application>().resources)
                val bitmap: Bitmap? = (drawable as? BitmapDrawable)?.bitmap
                if (bitmap != null) {
                    val palette = Palette.from(bitmap).generate()
                    val dom = palette.getDominantColor(0xFF8E8E8E.toInt())
                    val muted = palette.getDarkMutedColor(0xFF595959.toInt())
                    val deep = palette.getDarkVibrantColor(0xFF0D0D0D.toInt())
                    HeroWashColors(
                        dominant = Color(dom),
                        gradientTop = Color(muted),
                        gradientBottom = Color(deep),
                    )
                } else {
                    HeroWashColors()
                }
            }.getOrDefault(HeroWashColors())
            paletteCache[url] = colors
            withContext(Dispatchers.Main) {
                _heroWash.value = colors
            }
        }
    }
}
