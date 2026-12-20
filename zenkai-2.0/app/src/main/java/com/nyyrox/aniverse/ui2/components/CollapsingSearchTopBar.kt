package com.nyyrox.aniverse.ui2.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.ui2.motion.LocalReduceMotion
import com.nyyrox.aniverse.ui2.motion.ZenkaiMotion
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

object CollapsingTopBarDefaults {
    val HorizontalPadding = 24.dp          // SearchDesign.kt:109
    val SearchFieldHeight = 48.dp          // SearchDesign.kt:111
    val AvatarSize = 36.dp                 // SearchDesign.kt:113
    val TitleBlockHeight = 62.dp           // SearchDesign.kt:115
    val SettingsTitleBlockHeight = 88.dp   // MochySettingsScreen.kt:92
    val TopClearance = 18.dp               // SearchDesign.kt:117
    const val MaxBlurRadius = 42f          // SearchDesign.kt:259
    const val BlurSteps = 3                // SearchDesign.kt:262
    val HazeProgressiveBlurRadius = 21.dp  // 42f shader units mapped to dp for Haze
}

private object ElementBlurCache {
    private val cache = HashMap<Float, androidx.compose.ui.graphics.RenderEffect>()

    fun get(radiusPx: Float): androidx.compose.ui.graphics.RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || radiusPx <= 0.5f) return null
        return cache.getOrPut(radiusPx) {
            RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
    }
}

/**
 * Latch-and-settle collapse progress (0f expanded .. 1f collapsed) driven by ZenkaiMotion.Header.
 * Reference: SearchDesign.kt:167-189.
 */
@Composable
fun rememberCollapseProgress(listState: LazyListState): State<Float> {
    val density = LocalDensity.current
    val enterPx = with(density) { 24.dp.toPx() }
    val exitPx = with(density) { 6.dp.toPx() }
    val latch = remember(listState) { booleanArrayOf(false) }
    val collapsed by remember(listState, enterPx, exitPx) {
        derivedStateOf {
            val offset = listState.firstVisibleItemScrollOffset.toFloat()
            val next = when {
                listState.firstVisibleItemIndex > 0 -> true
                offset > enterPx -> true
                offset < exitPx -> false
                else -> latch[0]
            }
            latch[0] = next
            next
        }
    }
    val reduceMotion = LocalReduceMotion.current
    return animateFloatAsState(
        targetValue = if (collapsed) 1f else 0f,
        animationSpec = ZenkaiMotion.floatSpec(ZenkaiMotion.Header, reduceMotion),
        label = "searchCollapse",
    )
}

@Composable
fun searchTopBarHeight(
    withTitle: Boolean = true,
    extra: Dp = 0.dp,
    titleBlockHeight: Dp = CollapsingTopBarDefaults.TitleBlockHeight,
): Dp {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    return statusBar +
        CollapsingTopBarDefaults.TopClearance +
        (if (withTitle) titleBlockHeight else 0.dp) +
        CollapsingTopBarDefaults.SearchFieldHeight +
        extra +
        32.dp
}

/**
 * Breathing / collapsing top bar with progressive Haze glass + vertical scrim,
 * title block fade/scale/quantised-blur/translate, and gliding search field reserving avatar space.
 * Reference: SearchDesign.kt:213-412.
 */
@Composable
fun CollapsingSearchTopBar(
    hazeState: HazeState?,
    progressProvider: () -> Float,
    title: String?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
    titleContent: (@Composable () -> Unit)? = null,
    titleBlockHeight: Dp = CollapsingTopBarDefaults.TitleBlockHeight,
    below: (@Composable () -> Unit)? = null,
    field: @Composable () -> Unit,
) {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val pageColor = ZenkaiTokens.Background
    val density = LocalDensity.current
    val titleTravelPx = with(density) { titleBlockHeight.toPx() }
    val avatarReservePx = with(density) { (CollapsingTopBarDefaults.AvatarSize + 12.dp).toPx() }
    val avatarDropPx = with(density) {
        (CollapsingTopBarDefaults.SearchFieldHeight / 2 - titleBlockHeight / 2).toPx()
    }

    val p = progressProvider().coerceIn(0f, 1f)
    val visibleGlassHeight = statusBar +
        CollapsingTopBarDefaults.TopClearance +
        (if (title != null) titleBlockHeight * (1f - p) else 0.dp) +
        CollapsingTopBarDefaults.SearchFieldHeight +
        24.dp

    Box(modifier = modifier.fillMaxWidth().zIndex(2f)) {
        val showGlass by remember(progressProvider) { derivedStateOf { progressProvider() > 0.01f } }

        if (showGlass && hazeState != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(visibleGlassHeight)
                    .graphicsLayer { alpha = p }
                    .hazeEffect(
                        state = hazeState,
                        style = HazeStyle(
                            backgroundColor = pageColor,
                            tint = HazeTint(pageColor.copy(alpha = 0.55f)),
                            blurRadius = CollapsingTopBarDefaults.HazeProgressiveBlurRadius,
                        ),
                    ) {
                        progressive = HazeProgressive.verticalGradient(
                            startIntensity = 1f,
                            endIntensity = 0f,
                        )
                    },
            )
        }

        if (showGlass) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(visibleGlassHeight)
                    .drawWithCache {
                        val grad = Brush.verticalGradient(
                            0f to pageColor.copy(alpha = 0.98f),
                            0.55f to pageColor.copy(alpha = 0.84f),
                            0.85f to pageColor.copy(alpha = 0.42f),
                            1f to Color.Transparent,
                        )
                        onDrawBehind {
                            val prog = progressProvider().coerceIn(0f, 1f)
                            if (prog > 0.001f) {
                                drawRect(brush = grad, alpha = prog)
                            }
                        }
                    },
            )
        }

        Column(modifier = Modifier.padding(top = statusBar + CollapsingTopBarDefaults.TopClearance)) {
            if (title != null) {
                Box(
                    modifier = Modifier
                        .height(titleBlockHeight)
                        .fillMaxWidth()
                        .padding(horizontal = CollapsingTopBarDefaults.HorizontalPadding)
                        .graphicsLayer {
                            val p = progressProvider().coerceIn(0f, 1f)
                            val a = (1f - p * 1.6f).coerceIn(0f, 1f)
                            alpha = a
                            translationY = -p * titleTravelPx
                            val scale = 1f - p * 0.18f
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            val quantised = ((p * 14f) / 3f).toInt() * 3f
                            renderEffect = if (a > 0.001f) ElementBlurCache.get(quantised) else null
                        },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (titleContent != null) {
                        titleContent()
                    } else {
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(
                                text = title,
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 34.sp,
                                letterSpacing = (-0.05).em,
                                maxLines = 1,
                            )
                            if (subtitle != null) {
                                Text(
                                    text = subtitle,
                                    color = ZenkaiTokens.TextSubtitle,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        if (title != null) {
                            translationY = -progressProvider().coerceIn(0f, 1f) * titleTravelPx
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CollapsingTopBarDefaults.HorizontalPadding),
                ) {
                    Box(
                        modifier = if (trailing == null) {
                            Modifier.fillMaxWidth()
                        } else {
                            Modifier.layout { measurable, constraints ->
                                val reserve = if (title == null) {
                                    avatarReservePx
                                } else {
                                    avatarReservePx * progressProvider().coerceIn(0f, 1f)
                                }
                                val width = (constraints.maxWidth - reserve.toInt()).coerceAtLeast(0)
                                val placeable = measurable.measure(
                                    constraints.copy(minWidth = width, maxWidth = width),
                                )
                                layout(constraints.maxWidth, placeable.height) {
                                    placeable.place(0, 0)
                                }
                            }
                        },
                    ) {
                        field()
                    }
                }
                if (below != null) {
                    Spacer(Modifier.height(16.dp))
                    below()
                }
            }
        }

        if (trailing != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = statusBar + CollapsingTopBarDefaults.TopClearance,
                        end = CollapsingTopBarDefaults.HorizontalPadding,
                    )
                    .height(if (title == null) CollapsingTopBarDefaults.SearchFieldHeight else titleBlockHeight)
                    .graphicsLayer {
                        if (title != null) {
                            translationY = progressProvider().coerceIn(0f, 1f) * avatarDropPx
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                trailing()
            }
        }
    }
}

@Composable
fun SearchAvatar(
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = CollapsingTopBarDefaults.AvatarSize,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(ZenkaiTokens.SurfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "Profile",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = "Profile",
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun CollapsingSearchTopBarPreview() {
    ZenkaiTheme {
        val listState = rememberLazyListState()
        val collapse = rememberCollapseProgress(listState)
        val hazeState = remember { HazeState() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ZenkaiTokens.Background),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                item(key = "top_spacer") {
                    Spacer(Modifier.height(searchTopBarHeight(titleBlockHeight = CollapsingTopBarDefaults.SettingsTitleBlockHeight)))
                }
                items(18) { idx ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .height(64.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF1C1C1E))
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Item ${idx + 1}",
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                        )
                    }
                }
            }
            CollapsingSearchTopBar(
                hazeState = hazeState,
                progressProvider = { collapse.value },
                title = "Settings",
                titleBlockHeight = CollapsingTopBarDefaults.SettingsTitleBlockHeight,
                trailing = {
                    SearchAvatar(imageUrl = null, onClick = {})
                },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CollapsingTopBarDefaults.SearchFieldHeight)
                        .clip(RoundedCornerShape(50))
                        .background(ZenkaiTokens.SurfaceVariant)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = "Search settings...",
                        color = ZenkaiTokens.TextTertiary,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}
