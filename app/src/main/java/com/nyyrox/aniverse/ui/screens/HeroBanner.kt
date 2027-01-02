@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.nyyrox.aniverse.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.innertubex.pages.YTItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

internal class HeroSlide(
    val title: String,
    val subtitle: String,
    val covers: List<String?>,
    val tint: Color,
    val dice: Boolean = false,
    val items: List<YTItem> = emptyList(),
    val onItemClick: ((YTItem) -> Unit)? = null,
    val onRandomPick: ((YTItem?) -> Unit)? = null,
    val onClick: () -> Unit,
)

/** Swipeable banner: the cover stack fans, swipes interactively, and highlights on Random pick. */
@Composable
internal fun HeroBanner(slides: List<HeroSlide>, busy: Boolean) {
    if (slides.isEmpty()) return
    val pager = rememberPagerState { slides.size }
    val scope = rememberCoroutineScope()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(pager, contentPadding = PaddingValues(horizontal = 16.dp), pageSpacing = 12.dp) { i ->
            val slide = slides[i]
            fun off() = (pager.currentPage - i) + pager.currentPageOffsetFraction
            var rolls by remember { mutableIntStateOf(0) }
            var topCardIndex by remember(slide.title, slide.covers.size) { mutableIntStateOf(0) }
            var highlightedIdx by remember { mutableIntStateOf(-1) }
            var isPicking by remember { mutableStateOf(false) }

            val coverCount = maxOf(slide.covers.size, slide.items.size).coerceAtMost(6)

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(440.dp)
                    .graphicsLayer {
                        val s = 1f - off().absoluteValue.coerceAtMost(1f) * 0.08f
                        scaleX = s
                        scaleY = s
                    }
                    .clip(RoundedCornerShape(36.dp))
                    .background(
                        Brush.verticalGradient(
                            0f to slide.tint,
                            0.55f to slide.tint.copy(alpha = 0.35f),
                            1f to Color(0xFF101014),
                        )
                    ),
            ) {
                var stackDragX by remember { mutableFloatStateOf(0f) }
                val animStackDragX by animateFloatAsState(
                    targetValue = stackDragX,
                    spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                    label = "stackDragX",
                )

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(275.dp)
                        .pointerInput(coverCount) {
                            if (coverCount <= 1) return@pointerInput
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (stackDragX < -55f) {
                                        topCardIndex = (topCardIndex + 1) % coverCount
                                    } else if (stackDragX > 55f) {
                                        topCardIndex = (topCardIndex - 1 + coverCount) % coverCount
                                    }
                                    stackDragX = 0f
                                },
                                onDragCancel = { stackDragX = 0f },
                            ) { _, dx ->
                                stackDragX = (stackDragX + dx).coerceIn(-160f, 160f)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (coverCount > 0) {
                        val order = (0 until coverCount).sortedByDescending { slot ->
                            (slot - topCardIndex + coverCount) % coverCount
                        }
                        order.forEach { slot ->
                            val depth = (slot - topCardIndex + coverCount) % coverCount
                            val isFront = depth == 0
                            val isChosen = highlightedIdx == slot
                            val step = when (depth) {
                                0 -> 0
                                1 -> 1
                                2 -> -1
                                3 -> 2
                                4 -> -2
                                else -> 3
                            }
                            val targetScale = when {
                                isChosen -> 1.09f
                                isFront -> 1.0f
                                else -> (1f - depth * 0.08f).coerceAtLeast(0.68f)
                            }
                            val animScale by animateFloatAsState(
                                targetValue = targetScale,
                                spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
                                label = "cardScale$slot",
                            )
                            val animLift by animateDpAsState(
                                targetValue = if (isFront) (-6).dp else (depth * 7).dp,
                                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                                label = "cardLift$slot",
                            )
                            val animOffsetX by animateDpAsState(
                                targetValue = (step * 42).dp,
                                spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                                label = "cardOffX$slot",
                            )
                            val thumb = slide.covers.getOrNull(slot) ?: slide.items.getOrNull(slot)?.thumbnail
                            val item = slide.items.getOrNull(slot)
                            Art(
                                thumb,
                                Modifier
                                    .size(164.dp)
                                    .graphicsLayer {
                                        val o = off()
                                        val fan = 1f - o.absoluteValue.coerceAtMost(1f) * 0.55f
                                        val dragShift = if (isFront) animStackDragX else (-animStackDragX * 0.25f)
                                        val dragLift = if (isFront) -(animStackDragX.absoluteValue * 0.18f) else 0f
                                        translationX = animOffsetX.toPx() * fan + o * 90.dp.toPx() + dragShift
                                        translationY = animLift.toPx() + dragLift
                                        rotationZ = step * 6.5f * fan + (if (isFront) animStackDragX * 0.06f else 0f)
                                        scaleX = animScale
                                        scaleY = animScale
                                        shadowElevation = if (isChosen || isFront) 18.dp.toPx() else 8.dp.toPx()
                                        shape = RoundedCornerShape(22.dp)
                                        clip = true
                                    }
                                    .then(
                                        if (isChosen) {
                                            Modifier.border(2.5.dp, Color.White, RoundedCornerShape(22.dp))
                                        } else Modifier
                                    )
                                    .clickable {
                                        if (item != null && slide.onItemClick != null) {
                                            slide.onItemClick.invoke(item)
                                        } else if (!isFront) {
                                            topCardIndex = slot
                                        } else {
                                            slide.onClick()
                                        }
                                    },
                                RoundedCornerShape(22.dp),
                            )
                        }
                    }
                }
                Column(Modifier.align(Alignment.BottomStart).padding(24.dp)) {
                    Text(slide.title, color = Color.White, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(slide.subtitle, color = Color(0xB3FFFFFF), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            if (slide.dice) {
                                if (isPicking || busy) return@Button
                                rolls++
                                if (coverCount > 0) {
                                    isPicking = true
                                    scope.launch {
                                        val target = (0 until coverCount).random()
                                        val steps = coverCount + 3
                                        for (s in 0 until steps) {
                                            val idx = s % coverCount
                                            highlightedIdx = idx
                                            topCardIndex = idx
                                            delay(75L + s * 16L)
                                        }
                                        highlightedIdx = target
                                        topCardIndex = target
                                        delay(260L)
                                        val pickedItem = slide.items.getOrNull(target)
                                        isPicking = false
                                        highlightedIdx = -1
                                        if (slide.onRandomPick != null) {
                                            slide.onRandomPick.invoke(pickedItem)
                                        } else {
                                            slide.onClick()
                                        }
                                    }
                                } else {
                                    slide.onClick()
                                }
                            } else {
                                slide.onClick()
                            }
                        },
                        enabled = !(slide.dice && (busy || isPicking)),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        modifier = Modifier.height(52.dp),
                    ) {
                        if (slide.dice) {
                            Dice(rolls, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Random", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Rounded.Explore, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Explore", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(slides.size) { i ->
                val w by animateDpAsState(if (pager.currentPage == i) 24.dp else 8.dp, tween(350), label = "dot")
                Box(Modifier.size(w, 8.dp).clip(CircleShape).background(if (pager.currentPage == i) Color.White else Color(0x44FFFFFF)))
            }
        }
    }
}

/** Spins and flickers through faces in place inside the Random button each time [rolls] changes. */
@Composable
private fun Dice(rolls: Int, modifier: Modifier) {
    var face by remember { mutableIntStateOf(5) }
    val turn = remember { Animatable(0f) }
    LaunchedEffect(rolls) {
        if (rolls == 0) return@LaunchedEffect
        turn.snapTo(0f)
        turn.animateTo(1f, keyframes { durationMillis = 800; 0.7f at 450; 1.04f at 680 })
    }
    LaunchedEffect(rolls) {
        if (rolls > 0) repeat(8) { face = (1..6).random(); delay(90) }
    }
    Canvas(
        modifier.graphicsLayer {
            rotationZ = turn.value * 360f
            val pulse = 1f + 0.16f * (1f - (turn.value * 2f - 1f).absoluteValue.coerceAtMost(1f))
            scaleX = pulse
            scaleY = pulse
        },
    ) {
        drawRoundRect(Color(0xFF14141A), cornerRadius = CornerRadius(size.width * 0.24f))
        val a = 0.26f
        val b = 0.5f
        val c = 0.74f
        val pips = when (face) {
            1 -> listOf(b to b)
            2 -> listOf(a to a, c to c)
            3 -> listOf(a to a, b to b, c to c)
            4 -> listOf(a to a, c to a, a to c, c to c)
            5 -> listOf(a to a, c to a, b to b, a to c, c to c)
            else -> listOf(a to a, c to a, a to b, c to b, a to c, c to c)
        }
        pips.forEach { (x, y) -> drawCircle(Color.White, size.width * 0.095f, Offset(size.width * x, size.height * y)) }
    }
}
