package com.nyyrox.aniverse.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale

/**
 * Custom Zenkai Coins (ZC) emblem:
 * Minimal obsidian coin with crisp silver/crimson rim and angular Zenkai 'Z' core.
 */
@Composable
fun ZenkaiCoinIcon(
    size: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        // Dark obsidian coin body
        drawCircle(color = Color(0xFF141418), radius = r, center = center)
        // Outer silver-white hairline rim
        drawCircle(
            color = Color(0xFFE4E4E7),
            radius = r * 0.92f,
            center = center,
            style = Stroke(width = this.size.minDimension * 0.085f)
        )
        // Inner restrained crimson ring
        drawCircle(
            color = Color(0xFFF43F5E),
            radius = r * 0.72f,
            center = center,
            style = Stroke(width = this.size.minDimension * 0.045f)
        )
        // Angular Zenkai 'Z' glyph
        val zPath = Path().apply {
            val l = center.x - r * 0.34f
            val rX = center.x + r * 0.34f
            val top = center.y - r * 0.34f
            val bot = center.y + r * 0.34f
            moveTo(l, top)
            lineTo(rX, top)
            lineTo(l, bot)
            lineTo(rX, bot)
        }
        drawPath(
            path = zPath,
            color = Color.White,
            style = Stroke(
                width = this.size.minDimension * 0.12f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
fun ZenkaiCoinBadge(
    balance: Int,
    onClick: (() -> Unit)? = null,
    iconSize: Dp = 16.dp,
    fontSize: TextUnit = 12.5.sp,
    modifier: Modifier = Modifier
) {
    val formatted = NumberFormat.getNumberInstance(Locale.US).format(balance.coerceAtLeast(0))
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xFF121216))
            .border(1.dp, Color(0xFF23232B), CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ZenkaiCoinIcon(size = iconSize)
        Text(
            text = "$formatted ZC",
            color = Color.White,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold
        )
    }
}
