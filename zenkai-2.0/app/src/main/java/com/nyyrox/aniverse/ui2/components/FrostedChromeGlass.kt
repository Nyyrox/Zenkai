package com.nyyrox.aniverse.ui2.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * Frosted glass stadium chrome for floating bottom nav & mini player only.
 * Reference: FrostedGlass.kt:36-47 (#131313 at 78%, 2px white 5% hairline, 6.3dp shadow),
 * with solid #131313 fallback when blur is disabled or unsupported.
 */
@Composable
fun FrostedChromeGlass(
    hazeState: HazeState?,
    shape: Shape = RoundedCornerShape(50),
    enableBlur: Boolean = true,
    outlineCornerRadius: Dp? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val useBlur = enableBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null

    Box(
        modifier = modifier
            .shadow(
                elevation = ZenkaiTokens.ChromeShadowRadius,
                shape = shape,
                ambientColor = ZenkaiTokens.ChromeShadowColor,
                spotColor = ZenkaiTokens.ChromeShadowColor,
            )
            .clip(shape)
            .then(
                if (useBlur && hazeState != null) {
                    Modifier.hazeEffect(
                        state = hazeState,
                        style = HazeStyle(
                            backgroundColor = ZenkaiTokens.ChromeGlassColor,
                            tint = HazeTint(ZenkaiTokens.ChromeGlassColor.copy(alpha = 0.46f)),
                            blurRadius = ZenkaiTokens.ChromeHazeBlurRadius,
                        ),
                    )
                } else {
                    Modifier.background(ZenkaiTokens.ChromeGlassColor)
                }
            )
            .drawWithContent {
                drawContent()
                val stroke = Stroke(width = ZenkaiTokens.ChromeOutlineWidthPx)
                val half = ZenkaiTokens.ChromeOutlineWidthPx / 2f
                val r = outlineCornerRadius?.toPx()?.minus(half)?.coerceAtLeast(0f) ?: ((size.height / 2f) - half)
                drawRoundRect(
                    color = ZenkaiTokens.ChromeOutlineColor,
                    topLeft = Offset(half, half),
                    size = Size(
                        size.width - ZenkaiTokens.ChromeOutlineWidthPx,
                        size.height - ZenkaiTokens.ChromeOutlineWidthPx,
                    ),
                    cornerRadius = CornerRadius(r, r),
                    style = stroke,
                )
            },
        content = content,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun FrostedChromeGlassPreview() {
    ZenkaiTheme {
        val hazeState = remember { HazeState() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .background(ZenkaiTokens.Background)
                .padding(horizontal = ZenkaiTokens.NavBarMarginH),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxSize().hazeSource(hazeState))
            FrostedChromeGlass(
                hazeState = hazeState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ZenkaiTokens.NavBarHeight),
            ) {
                Text(
                    text = "FrostedChromeGlass",
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}
