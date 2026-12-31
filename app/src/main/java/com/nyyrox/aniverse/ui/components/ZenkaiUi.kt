package com.nyyrox.aniverse.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.ui.theme.LocalIsDark
import com.nyyrox.aniverse.ui.theme.OutfitFontFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Zenkai monochrome kit: tokens, haptics, press motion, grouped rows, bento tiles,
 * collapsing header and progressive top blur.
 */

// ───────────────────────── tokens ─────────────────────────

data class ZkColors(
    val bg: Color,
    val card: Color,
    val cardHigh: Color,
    val ink: Color,
    val muted: Color,
    val faint: Color,
)

private val ZkDark = ZkColors(
    bg = Color(0xFF000000), card = Color(0xFF141414), cardHigh = Color(0xFF242424),
    ink = Color(0xFFF2F2F2), muted = Color(0xFF9A9A9A), faint = Color(0xFF5C5C5C),
)
private val ZkLight = ZkColors(
    bg = Color(0xFFF3F3F3), card = Color(0xFFFFFFFF), cardHigh = Color(0xFFE6E6E6),
    ink = Color(0xFF0D0D0D), muted = Color(0xFF636363), faint = Color(0xFF9C9C9C),
)

val zkColors: ZkColors
    @Composable get() = if (LocalIsDark.current) ZkDark else ZkLight

private val GroupShape = RoundedCornerShape(25.dp)
private val RowShape = RoundedCornerShape(6.dp)
private val TileShape = RoundedCornerShape(25.dp)

// ───────────────────────── haptics ─────────────────────────

/** Uses the View API, so it follows the system haptics setting and needs no permission. */
class ZkHaptics(private val view: View) {
    fun tap() = play(HapticFeedbackConstants.CONTEXT_CLICK)
    fun tick() = play(HapticFeedbackConstants.CLOCK_TICK)
    fun toggle(on: Boolean) = play(
        if (Build.VERSION.SDK_INT >= 34) {
            if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
        } else HapticFeedbackConstants.CONTEXT_CLICK
    )
    fun reject() = play(
        if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
    )
    private fun play(type: Int) {
        if (com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.level <= 0) return
        if (!view.performHapticFeedback(type, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)) {
            com.nyyrox.aniverse.util.AppHaptics.tick(view.context)
        }
    }
}

@Composable
fun rememberZkHaptics(): ZkHaptics {
    val view = LocalView.current
    return remember(view) { ZkHaptics(view) }
}

// ───────────────────────── motion ─────────────────────────

/** Spring press-in plus a tap haptic. Scale is read in the draw phase only. */
@Composable
fun Modifier.zkPressable(
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    haptic: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    val reduceMotion = com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.reduceMotion
    val haptics = rememberZkHaptics()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(
        if (pressed && !reduceMotion) pressedScale else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "zkPress",
    )
    return this
        .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button) {
            if (haptic) haptics.tap()
            onClick()
        }
}

/** Staggered rise-in. Use only in non-lazy columns so it plays once per page visit. */
@Composable
fun Modifier.zkEnter(order: Int): Modifier {
    val reduceMotion = com.nyyrox.aniverse.ui.theme.ZenkaiHaptics.reduceMotion
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
        } else {
            delay(order.coerceIn(0, 8) * 40L)
            progress.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow))
        }
    }
    return graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * 32.dp.toPx()
    }
}

// ───────────────────────── progressive blur ─────────────────────────

/** Records the content into [layer] so a bar drawn above it can blur it. Put this BEFORE background(). */
fun Modifier.zkBackdropSource(layer: GraphicsLayer): Modifier = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

/**
 * Frosted strip for the top edge: blur is strongest at the status bar and fades to nothing.
 * Must sit at the top-left of the same box as the source. Android 11 and older get the scrim only.
 * [redrawKey] is read while drawing so the strip repaints as the content scrolls.
 */
@Composable
fun ZkTopBlur(
    source: GraphicsLayer,
    height: Dp,
    tint: Color,
    modifier: Modifier = Modifier,
    redrawKey: () -> Any = { Unit },
) {
    Box(modifier.fillMaxWidth().height(height)) {
        if (Build.VERSION.SDK_INT >= 31) {
            BlurBand(source, 10.dp, 1f, redrawKey)
            BlurBand(source, 26.dp, 0.6f, redrawKey)
        }
        val scrim = if (Build.VERSION.SDK_INT >= 31) 0.78f else 0.96f
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to tint.copy(alpha = scrim),
                    0.55f to tint.copy(alpha = scrim * 0.6f),
                    1f to tint.copy(alpha = 0f),
                )
            )
        )
    }
}

@Composable
private fun BlurBand(source: GraphicsLayer, radius: Dp, reach: Float, redrawKey: () -> Any) {
    val blurred = rememberGraphicsLayer()
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                redrawKey()
                val r = radius.toPx()
                blurred.renderEffect = BlurEffect(r, r, TileMode.Clamp)
                blurred.record(IntSize(size.width.roundToInt(), size.height.roundToInt())) { drawLayer(source) }
                drawLayer(blurred)
                drawRect(
                    Brush.verticalGradient(0f to Color.Black, reach * 0.5f to Color.Black, reach to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            }
    )
}

// ───────────────────────── scaffold ─────────────────────────

/**
 * Page with a large title that shrinks into the bar while a progressive blur fades in.
 */
@Composable
fun ZkScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    bottomPadding: Dp = 110.dp,
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = zkColors
    val backdrop = rememberGraphicsLayer()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val headerSpace = statusTop + if (onBack != null) 124.dp else 92.dp
    val collapseRange = with(LocalDensity.current) { 72.dp.toPx() }
    val collapse = { (scroll.value / collapseRange).coerceIn(0f, 1f) }

    Box(modifier.fillMaxSize().background(c.bg)) {
        Column(
            Modifier
                .fillMaxSize()
                .zkBackdropSource(backdrop)
                .background(c.bg)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(headerSpace))
            content()
            Spacer(Modifier.height(bottomPadding))
        }

        ZkTopBlur(
            source = backdrop,
            height = statusTop + 80.dp,
            tint = c.bg,
            modifier = Modifier.graphicsLayer { alpha = collapse() },
            redrawKey = { scroll.value },
        )

        if (onBack != null) {
            Box(
                Modifier
                    .padding(start = 16.dp, top = statusTop + 12.dp)
                    .size(44.dp)
                    .zkPressable(pressedScale = 0.88f, onClick = onBack)
                    .clip(CircleShape)
                    .background(c.cardHigh),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = c.ink, modifier = Modifier.size(20.dp)) }
        }

        Text(
            title,
            color = c.ink,
            fontFamily = OutfitFontFamily,
            fontSize = 36.sp,
            lineHeight = 44.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(start = 20.dp, end = 72.dp, top = statusTop)
                .graphicsLayer {
                    val p = collapse()
                    val scale = 1f - 0.4f * p
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                    val expandedY = if (onBack != null) 68.dp.toPx() else 32.dp.toPx()
                    val collapsedY = 34.dp.toPx() - size.height * 0.6f / 2f
                    translationY = expandedY + (collapsedY - expandedY) * p
                    translationX = if (onBack != null) 52.dp.toPx() * p else 0f
                    if (Build.VERSION.SDK_INT >= 31) {
                        // soft focus pull while the title is in flight
                        val r = sin(p * PI.toFloat()) * 6.dp.toPx()
                        renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Decal) else null
                    }
                },
        )
    }
}

// ───────────────────────── grouped rows ─────────────────────────

@Composable
fun ZkSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, color = zkColors.ink, fontFamily = OutfitFontFamily, fontSize = 19.sp,
        fontWeight = FontWeight.Bold, modifier = modifier.padding(start = 6.dp, top = 14.dp),
    )
}

/** Connected card stack: big outer corners, small inner corners, 2dp seams. */
@Composable
fun ZkGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(GroupShape),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

/** Base surface for custom content inside a [ZkGroup]. */
@Composable
fun ZkBlock(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RowShape).background(zkColors.card).padding(16.dp),
        content = content,
    )
}

@Composable
private fun ZkBadge(icon: ImageVector) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(zkColors.cardHigh), Alignment.Center) {
        Icon(icon, null, Modifier.size(20.dp), tint = zkColors.ink)
    }
}

@Composable
private fun RowScope.ZkLabels(title: String, subtitle: String?) {
    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
        Text(title, color = zkColors.ink, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, color = zkColors.muted, fontSize = 12.5.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
fun ZkRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.zkPressable(enabled, 0.98f, onClick = onClick).zenkaiFocus(RowShape) else Modifier)
            .clip(RowShape)
            .background(zkColors.card)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZkBadge(icon)
        ZkLabels(title, subtitle)
        if (trailing != null) trailing()
        else if (onClick != null) Icon(Icons.Default.ChevronRight, null, tint = zkColors.faint)
    }
}

@Composable
fun ZkSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?) {
    val c = zkColors
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        thumbContent = if (checked) {
            { Icon(Icons.Default.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
        } else null,
        colors = SwitchDefaults.colors(
            checkedThumbColor = c.bg, checkedTrackColor = c.ink, checkedIconColor = c.ink,
            uncheckedThumbColor = c.muted, uncheckedTrackColor = c.cardHigh, uncheckedBorderColor = c.faint,
        ),
    )
}

@Composable
fun ZkSwitchRow(icon: ImageVector, title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = rememberZkHaptics()
    val change: (Boolean) -> Unit = { haptics.toggle(it); onChange(it) }
    Row(
        Modifier
            .fillMaxWidth()
            .zkPressable(pressedScale = 0.98f, haptic = false) { change(!checked) }
            .clip(RowShape)
            .background(zkColors.card)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZkBadge(icon)
        ZkLabels(title, subtitle)
        ZkSwitch(checked, change)
    }
}

/** Title, hint and a full-width connected segmented control. */
@Composable
fun <T> ZkChoiceRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    options: List<Pair<T, String>>,
    selected: T,
    enabled: Boolean = true,
    onSelect: (T) -> Unit,
) {
    val c = zkColors
    val haptics = rememberZkHaptics()
    ZkBlock {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZkBadge(icon)
            ZkLabels(title, subtitle)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp).clip(CircleShape).background(c.cardHigh).padding(3.dp)
        ) {
            options.forEach { (value, label) ->
                val on = value == selected
                val fill by animateColorAsState(if (on) c.ink else Color.Transparent, label = "segFill")
                val text by animateColorAsState(if (on) c.bg else if (enabled) c.muted else c.faint, label = "segText")
                Box(
                    Modifier
                        .weight(1f)
                        .zkPressable(enabled, 0.94f, haptic = false) { haptics.tick(); onSelect(value) }
                        .zenkaiFocus(CircleShape)
                        .clip(CircleShape)
                        .background(fill)
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
            }
        }
    }
}

// ───────────────────────── bento tiles ─────────────────────────

@Composable
fun ZkTile(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = zkColors
    Box(
        modifier
            .height(132.dp)
            .zkPressable(pressedScale = 0.95f, onClick = onClick)
            .zenkaiFocus(TileShape)
            .clip(TileShape)
            .background(c.card),
    ) {
        // oversized cropped watermark for depth without colour
        Icon(
            icon, null, tint = c.ink.copy(alpha = 0.05f),
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 22.dp, y = (-14).dp).size(104.dp),
        )
        Icon(icon, null, tint = c.ink, modifier = Modifier.padding(18.dp).size(24.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
            Text(title, color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = c.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
