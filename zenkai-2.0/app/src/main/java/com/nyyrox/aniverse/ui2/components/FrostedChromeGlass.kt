package com.nyyrox.aniverse.ui2.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

/**
 * Frosted glass stadium chrome for floating bottom nav & mini player only.
 * Reference: FrostedGlass.kt:36-47 (#131313 at 78%, 48dp blur, 2px white 5% hairline, 6.3dp shadow).
 */
@Composable
fun FrostedChromeGlass(
    hazeState: HazeState?,
    shape: Shape = RoundedCornerShape(50),
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val useBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null
    val baseBg = if (useBlur) {
        ZenkaiTokens.ChromeGlassColor.copy(alpha = ZenkaiTokens.ChromeFrostAlpha)
    } else {
        ZenkaiTokens.ChromeGlassColor
    }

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
                    Modifier.hazeEffect(state = hazeState) {
                        blurRadius = ZenkaiTokens.ChromeBlurRadius
                    }
                } else {
                    Modifier
                }
            )
            .background(baseBg)
            .drawWithContent {
                drawContent()
                val stroke = Stroke(width = ZenkaiTokens.ChromeOutlineWidthPx)
                val half = ZenkaiTokens.ChromeOutlineWidthPx / 2f
                val r = (size.height / 2f) - half
                drawRoundRect(
                    color = ZenkaiTokens.ChromeOutlineColor,
                    topLeft = Offset(half, half),
                    size = Size(size.width - ZenkaiTokens.ChromeOutlineWidthPx, size.height - ZenkaiTokens.ChromeOutlineWidthPx),
                    cornerRadius = CornerRadius(r, r),
                    style = stroke,
                )
            },
        content = content,
    )
}
