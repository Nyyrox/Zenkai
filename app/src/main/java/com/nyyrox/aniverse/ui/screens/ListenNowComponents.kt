package com.nyyrox.aniverse.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.runtime.State

/**
 * One place for the home-screen typography. Everything on Listen Now should use these
 * so the fonts stop drifting between sections.
 * To use a custom font, change [HomeFont] once (e.g. a Google Font via androidx.compose.ui.text.googlefonts).
 */
internal val HomeFont: FontFamily = FontFamily.SansSerif

internal object HomeType {
    val Title = TextStyle(fontFamily = HomeFont, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp, color = Color.White)
    val Subtitle = TextStyle(fontFamily = HomeFont, fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal, color = Color(0x99FFFFFF))
    val Overline = TextStyle(fontFamily = HomeFont, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.6.sp, color = Color(0x99FFFFFF))
    val CardTitle = TextStyle(fontFamily = HomeFont, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp, color = Color.White)
    val CardSub = TextStyle(fontFamily = HomeFont, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Normal, color = Color(0xA6FFFFFF))
    val Chip = TextStyle(fontFamily = HomeFont, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp, color = Color.White)
}

/** Section header used above every shelf on Listen Now. */
@Composable
internal fun HomeSectionHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 20.dp)) {
        Text(title, style = HomeType.Title)
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = HomeType.Subtitle)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Moods
// ─────────────────────────────────────────────────────────────────────────────

data class MoodUi(val label: String, val icon: ImageVector, val color: Color)

/**
 * Mood tiles. Each tile:
 *  • drops in with a staggered spring (slide + scale + fade)
 *  • then keeps a slow idle float / tilt on its icon so the row feels alive
 *  • squishes on press
 */
@Composable
fun MoodSection(
    moods: List<MoodUi>,
    onMoodClick: (MoodUi) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Moods",
    subtitle: String? = "Pick a vibe",
) {
    // ONE clock for every icon (instead of one infinite animation per tile)
    val clock = rememberInfiniteTransition(label = "moodClock")
    val phase = clock.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "moodPhase",
    )
    Column(modifier) {
        HomeSectionHeader(title, subtitle)
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(moods, key = { _, m -> m.label }) { index, mood ->
                MoodTile(mood = mood, index = index, phase = phase, onClick = { onMoodClick(mood) })
            }
        }
    }
}

@Composable
private fun MoodTile(mood: MoodUi, index: Int, phase: State<Float>, onClick: () -> Unit) {
    // entrance
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 70L)
        enter.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) 0.92f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )

    val shape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    Column(
        modifier = Modifier
            .width(92.dp)
            .graphicsLayer {
                val e = enter.value
                alpha = e.coerceIn(0f, 1f)
                translationY = (1f - e) * 36.dp.toPx()
                scaleX = (0.6f + 0.4f * e) * press
                scaleY = (0.6f + 0.4f * e) * press
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(mood.color.copy(alpha = 0.30f), Color(0x0AFFFFFF))))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .shadow(10.dp, CircleShape, ambientColor = mood.color, spotColor = mood.color)
                .clip(CircleShape)
                .background(mood.color.copy(alpha = 0.22f))
                .border(1.dp, mood.color.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = mood.icon,
                contentDescription = mood.label,
                tint = Color.White,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        // read in the layer phase: no recomposition, tiles just sit out of phase
                        val f = sin(2.0 * PI * (phase.value + index * 0.13)).toFloat()
                        translationY = f * 2.5.dp.toPx()
                        rotationZ = f * 5f
                    },
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(mood.label, style = HomeType.Chip, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Shuffle + Continue
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Two big quick-action cards at the top of Listen Now.
 * If there is nothing to continue ([continueTitle] == null) Shuffle takes the full width.
 */
@Composable
fun QuickPlayRow(
    onShuffleAll: () -> Unit,
    modifier: Modifier = Modifier,
    continueTitle: String? = null,
    continueSubtitle: String? = null,
    continueProgress: Float = 0f,
    onContinue: () -> Unit = {},
    continueArt: @Composable (Modifier) -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(96.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShuffleCard(onClick = onShuffleAll, modifier = Modifier.weight(1f).fillMaxHeight())
        if (continueTitle != null) {
            ContinueCard(
                title = continueTitle,
                subtitle = continueSubtitle.orEmpty(),
                progress = continueProgress,
                onClick = onContinue,
                art = continueArt,
                modifier = Modifier.weight(1.45f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun ShuffleCard(onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) 0.95f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "shufflePress",
    )
    // Plays a few playful swings then stops (an endless loop only burns battery)
    val swing = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        repeat(3) {
            swing.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
            swing.animateTo(-1f, tween(450, easing = FastOutSlowInEasing))
        }
        swing.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
    }
    val shape = RoundedCornerShape(32.dp)
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = press; scaleY = press }
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color.White, Color(0xFFD9D9DE))))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0xFF0A0A0A)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Shuffle,
                null,
                tint = Color.White,
                modifier = Modifier
                    .size(19.dp)
                    .graphicsLayer { rotationZ = swing.value * 10f },
            )
        }
        Column {
            Text(
                "Shuffle",
                style = HomeType.CardTitle.copy(color = Color(0xFF0A0A0A), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold),
            )
            Text("Surprise me", style = HomeType.CardSub.copy(color = Color(0x990A0A0A)))
        }
    }
}

@Composable
private fun ContinueCard(
    title: String,
    subtitle: String,
    progress: Float,
    onClick: () -> Unit,
    art: @Composable (Modifier) -> Unit,
    modifier: Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) 0.96f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "continuePress",
    )
    val animatedProgress by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600), label = "continueProgress")
    val shape = RoundedCornerShape(32.dp)
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = press; scaleY = press }
            .clip(shape)
            .background(Color(0x14FFFFFF))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Row(
            Modifier.fillMaxSize().padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            art(Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("CONTINUE", style = HomeType.Overline)
                Spacer(Modifier.height(3.dp))
                Text(title, style = HomeType.CardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = HomeType.CardSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayArrow, "Continue", tint = Color(0xFF0A0A0A), modifier = Modifier.size(22.dp))
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(3.dp)
                .background(Color(0x1FFFFFFF)),
        ) {
            Box(Modifier.fillMaxWidth(animatedProgress).fillMaxHeight().background(Color.White))
        }
    }
}
