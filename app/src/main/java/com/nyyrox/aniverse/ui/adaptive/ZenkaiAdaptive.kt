package com.nyyrox.aniverse.ui.adaptive

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Unified runtime window & input profile for Phone, Tablet, and Android TV.
 * Single source of truth across screens, players, readers, and navigation rails.
 */
data class ZenkaiDeviceProfile(
    val isTv: Boolean = false,
    val isTablet: Boolean = false,
    val isExpanded: Boolean = false,
    val isLandscape: Boolean = false,
    val widthDp: Int = 390,
    val heightDp: Int = 844
) {
    val usesRail: Boolean get() = isTv || isTablet
    val isCompactPhone: Boolean get() = !usesRail
    val horizontalPadding: Dp get() = screenHorizontalPadding
    val adaptiveColumns: Int get() = adaptiveColumns(3, tabletCols = 4, tvCols = 5)
    val useTwoPaneDetail: Boolean get() = isTv || widthDp >= 720

    val screenHorizontalPadding: Dp
        get() = when {
            isTv -> 28.dp
            isExpanded -> 24.dp
            isTablet -> 20.dp
            else -> 16.dp
        }

    val maxReadableWidth: Dp
        get() = when {
            isTv -> 1360.dp
            isExpanded -> 1240.dp
            isTablet -> 960.dp
            else -> 600.dp
        }

    val posterCardWidth: Dp
        get() = when {
            isTv -> 156.dp
            isExpanded -> 148.dp
            isTablet -> 136.dp
            else -> 118.dp
        }

    val posterCardHeight: Dp
        get() = when {
            isTv -> 224.dp
            isExpanded -> 212.dp
            isTablet -> 196.dp
            else -> 172.dp
        }

    val wideCardWidth: Dp
        get() = when {
            isTv -> 276.dp
            isExpanded -> 252.dp
            isTablet -> 236.dp
            else -> 212.dp
        }

    val heroHeight: Dp
        get() = when {
            isTv -> 470.dp
            isExpanded -> 460.dp
            isTablet -> 440.dp
            else -> 510.dp
        }

    val gridMinCardWidth: Dp
        get() = when {
            isTv -> 164.dp
            isExpanded -> 154.dp
            isTablet -> 144.dp
            else -> 126.dp
        }

    fun adaptiveColumns(compactCols: Int, tabletCols: Int = compactCols + 2, tvCols: Int = compactCols + 3): Int {
        return when {
            isTv || isExpanded -> tvCols
            isTablet -> tabletCols
            else -> compactCols
        }
    }
}

val LocalZenkaiDeviceProfile = staticCompositionLocalOf { ZenkaiDeviceProfile() }

fun detectIsTvDevice(context: Context): Boolean {
    val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    if (uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) return true
    val pm = context.packageManager
    val hasLeanback = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    val hasTouch = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    return hasLeanback && !hasTouch
}

@Composable
fun rememberZenkaiDeviceProfile(): ZenkaiDeviceProfile {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isTv = remember(context, config.uiMode) { detectIsTvDevice(context) }
    val widthDp = config.screenWidthDp
    val heightDp = config.screenHeightDp
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE || widthDp > heightDp
    val isTablet = !isTv && (widthDp >= 600 || (isLandscape && config.smallestScreenWidthDp >= 560))
    val isExpanded = widthDp >= 900 || isTv
    return remember(isTv, isTablet, isExpanded, isLandscape, widthDp, heightDp) {
        ZenkaiDeviceProfile(
            isTv = isTv,
            isTablet = isTablet,
            isExpanded = isExpanded,
            isLandscape = isLandscape,
            widthDp = widthDp,
            heightDp = heightDp
        )
    }
}

/**
 * Attaches high-contrast D-pad focus visuals (scale lift + crisp ring + subtle glow fill)
 * without breaking existing touch press animations or `MutableInteractionSource` wiring.
 */
fun Modifier.zenkaiFocus(
    shape: Shape = RoundedCornerShape(14.dp),
    scaleOnFocus: Float = 1.045f,
    focusBorderColor: Color = Color.White,
    focusFillColor: Color = Color(0x1EFFFFFF),
    borderWidth: Dp = 2.dp,
    interactionSource: MutableInteractionSource? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null
): Modifier = composed {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val isFocused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isFocused) scaleOnFocus else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "zkFocusScale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) focusBorderColor else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "zkFocusBorder"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isFocused) focusFillColor else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "zkFocusFill"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .onFocusChanged { state ->
            onFocusChanged?.invoke(state.isFocused)
        }
        .then(
            if (isFocused) {
                Modifier
                    .background(bgColor, shape)
                    .border(borderWidth, borderColor, shape)
            } else {
                Modifier
            }
        )
}

/**
 * Replaces touch-only clickables with a D-pad focusable, keyboard-enterable, touch-clickable modifier.
 */
fun Modifier.zenkaiFocusableClickable(
    shape: Shape = RoundedCornerShape(14.dp),
    enabled: Boolean = true,
    scaleOnFocus: Float = 1.045f,
    focusBorderColor: Color = Color.White,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed && enabled -> 0.94f
            focused && enabled -> scaleOnFocus
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "zkBtnScale"
    )

    val reqModifier = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
    this
        .then(reqModifier)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(
            if (focused && enabled) {
                Modifier
                    .background(Color(0x1CFFFFFF), shape)
                    .border(2.dp, focusBorderColor, shape)
            } else {
                Modifier
            }
        )
        .clip(shape)
        .onPreviewKeyEvent { ev ->
            if (enabled && ev.type == KeyEventType.KeyUp &&
                (ev.key == Key.DirectionCenter || ev.key == Key.Enter || ev.key == Key.NumPadEnter)
            ) {
                onClick()
                true
            } else {
                false
            }
        }
        .clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Centers page content within [maxWidth] on large Tablets / Android TV while filling phone widths.
 */
@Composable
fun ZenkaiAdaptiveContentFrame(
    modifier: Modifier = Modifier,
    maxWidth: Dp = LocalZenkaiDeviceProfile.current.maxReadableWidth,
    contentAlignment: Alignment = Alignment.TopCenter,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = contentAlignment
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth)
        ) {
            content()
        }
    }
}

/**
 * Visible, D-pad focusable TV/Tablet action pill so every screen exposes explicit remote buttons.
 */
@Composable
fun ZenkaiTvActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val bg = when {
        focused -> Color.White
        highlighted -> Color(0x28FFFFFF)
        else -> Color(0x14FFFFFF)
    }
    val fg = if (focused) Color(0xFF09090B) else Color.White

    Surface(
        modifier = modifier
            .zenkaiFocus(
                shape = RoundedCornerShape(999.dp),
                scaleOnFocus = 1.06f,
                focusBorderColor = Color.White,
                focusFillColor = Color.Transparent,
                interactionSource = source
            )
            .clip(RoundedCornerShape(999.dp))
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) Color.White else Color(0x2EFFFFFF)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                color = fg,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
