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
import com.nyyrox.aniverse.data.tmdb.TmdbRepository
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import kotlinx.coroutines.Dispatchers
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

    private val _sections = MutableStateFlow<Map<String, HomeSectionState>>(emptyMap())
    val sections: StateFlow<Map<String, HomeSectionState>> = _sections.asStateFlow()

    private val _hero = MutableStateFlow<HomeHeroItem?>(null)
    val hero: StateFlow<HomeHeroItem?> = _hero.asStateFlow()

    private val _heroWash = MutableStateFlow(HeroWashColors())
    val heroWash: StateFlow<HeroWashColors> = _heroWash.asStateFlow()

    private val loadedKeys = mutableSetOf<String>()

    fun ensureLoaded(activeSections: List<Section>) {
        val toLoad = activeSections.filter { sec ->
            sec.kind != SectionKind.CONTINUE && sec.kind != SectionKind.HUB && sec.id !in loadedKeys
        }
        if (toLoad.isEmpty()) return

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
                if (next is HomeSectionState.Data && _hero.value == null && next.items.isNotEmpty()) {
                    val first = next.items.firstOrNull { !it.imageUrl.isNullOrBlank() } ?: next.items.first()
                    var heroItem = HomeHeroItem(
                        id = first.id,
                        media = first.media,
                        title = first.title,
                        subtitle = first.subtitle,
                        imageUrl = first.imageUrl,
                        sourceKey = first.sourceKey,
                    )
                    if (first.media == Media.ANIME) {
                        val aniId = first.id.toIntOrNull() ?: 0
                        val tmdbArt = runCatching {
                            TmdbRepository.getArtwork(
                                anilistId = aniId,
                                title = first.title,
                            )
                        }.getOrNull()
                        val tmdbBackdrop = tmdbArt?.backdropUrl?.takeIf { it.isNotBlank() }
                        if (tmdbBackdrop != null) {
                            heroItem = heroItem.copy(imageUrl = tmdbBackdrop)
                        }
                    }
                    _hero.value = heroItem
                    heroItem.imageUrl?.let { extractWash(it) }
                }
            }
        }
    }

    fun retrySection(section: Section) {
        _sections.value = _sections.value + (section.id to HomeSectionState.Loading)
        viewModelScope.launch {
            val next = try {
                HomeSectionState.Data(repository.loadSection(section))
            } catch (_: Throwable) {
                HomeSectionState.Error
            }
            _sections.value = _sections.value + (section.id to next)
        }
    }

    fun trendingForSearch(): List<SearchItem> =
        _sections.value.values
            .filterIsInstance<HomeSectionState.Data>()
            .flatMap { it.items.take(4) }
            .take(10)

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
