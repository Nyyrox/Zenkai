package com.nyyrox.aniverse.ui.screens.character

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.character.*
import com.nyyrox.aniverse.ui.screens.HomePalette
import com.nyyrox.aniverse.ui.theme.mochyPress
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun InfoOriginBadge(origin: InfoOriginTag, modifier: Modifier = Modifier) {
    val (bg, fg) = when (origin) {
        InfoOriginTag.CANON -> Color(0xFF132A1E) to Color(0xFF34D399)
        InfoOriginTag.AI_ANALYZED -> Color(0xFF1B1F3A) to Color(0xFF818CF8)
        InfoOriginTag.FAN_INTERPRETATION -> Color(0xFF2E1E14) to Color(0xFFFBBF24)
        InfoOriginTag.DISPUTED -> Color(0xFF2A181B) to Color(0xFFF87171)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = origin.label.uppercase(),
            color = fg,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
internal fun SpoilerProtectedBlock(
    text: String,
    isSpoiler: Boolean,
    shieldEnabled: Boolean,
    p: HomePalette,
    modifier: Modifier = Modifier
) {
    var revealed by remember(text, shieldEnabled) { mutableStateOf(false) }
    val hidden = isSpoiler && shieldEnabled && !revealed

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (hidden) (if (p.dark) Color(0xFF1A1519) else Color(0xFFF3E8EE)) else Color.Transparent)
            .then(
                if (hidden) Modifier
                    .border(1.dp, p.accentA.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .clickable { revealed = true }
                    .padding(12.dp)
                else Modifier
            )
    ) {
        if (hidden) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = p.accentA, modifier = Modifier.size(15.dp))
                Text(
                    text = "Spoiler Protected — Tap to reveal",
                    color = p.accentA,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            Text(
                text = text,
                color = p.text,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
fun PowerRadarChartCanvas(
    axes: List<PowerStatAxis>,
    secondaryAxes: List<PowerStatAxis>? = null,
    accentA: Color,
    accentB: Color = Color(0xFF38BDF8),
    gridColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val hasPrimaryStats = axes.any { it.value != null }
    val hasSecondaryStats = secondaryAxes?.any { it.value != null } == true
    if (!hasPrimaryStats && !hasSecondaryStats) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(gridColor.copy(alpha = 0.08f))
                .padding(horizontal = 16.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No combat stats yet. Run AI Enrich to analyze the 6-axis Power Radar.",
                color = labelColor.copy(alpha = 0.72f),
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center
            )
        }
        return
    }
    val displayAxes = if (axes.size >= 3) axes.take(6) else listOf(
        PowerStatAxis("str", "STR", null, InfoOriginTag.DISPUTED),
        PowerStatAxis("spd", "SPD", null, InfoOriginTag.DISPUTED),
        PowerStatAxis("dur", "DUR", null, InfoOriginTag.DISPUTED),
        PowerStatAxis("int", "INT", null, InfoOriginTag.DISPUTED),
        PowerStatAxis("nrg", "NRG", null, InfoOriginTag.DISPUTED),
        PowerStatAxis("cmb", "CMB", null, InfoOriginTag.DISPUTED)
    )
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(axes) { started = true }
    val anim by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(700),
        label = "radarAnim"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(230.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(22.dp)) {
                val n = displayAxes.size
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = minOf(cx, cy)

                // Concentric rings (25%, 50%, 75%, 100%)
                for (ring in 1..4) {
                    val r = radius * (ring / 4f)
                    val path = Path()
                    for (i in 0 until n) {
                        val angle = -PI / 2.0 + (2.0 * PI * i / n)
                        val x = cx + (r * cos(angle)).toFloat()
                        val y = cy + (r * sin(angle)).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(path, color = gridColor.copy(alpha = 0.25f), style = Stroke(width = 1.2f))
                }

                // Spokes
                for (i in 0 until n) {
                    val angle = -PI / 2.0 + (2.0 * PI * i / n)
                    drawLine(
                        color = gridColor.copy(alpha = 0.25f),
                        start = Offset(cx, cy),
                        end = Offset(cx + (radius * cos(angle)).toFloat(), cy + (radius * sin(angle)).toFloat()),
                        strokeWidth = 1.2f
                    )
                }

                fun drawPoly(polyAxes: List<PowerStatAxis>, col: Color) {
                    val path = Path()
                    for (i in 0 until n) {
                        val v = (polyAxes.getOrNull(i)?.value ?: 0).coerceIn(0, 100) / 100f * anim
                        val angle = -PI / 2.0 + (2.0 * PI * i / n)
                        val x = cx + (radius * v * cos(angle)).toFloat()
                        val y = cy + (radius * v * sin(angle)).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(path, color = col.copy(alpha = 0.24f))
                    drawPath(path, color = col, style = Stroke(width = 3f))
                }

                if (secondaryAxes != null && secondaryAxes.isNotEmpty()) {
                    drawPoly(secondaryAxes, accentB)
                }
                drawPoly(displayAxes, accentA)
            }
        }

        // Compact axis legend pills
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            items(displayAxes) { ax ->
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(gridColor.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(ax.label.take(10), color = labelColor.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    Text(
                        text = ax.value?.toString() ?: "—",
                        color = if (ax.value != null) accentA else labelColor.copy(alpha = 0.5f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
internal fun RelationshipNetworkStrip(
    centerName: String,
    centerImage: String?,
    nodes: List<RelationshipNode>,
    p: HomePalette,
    onCharacterClick: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (p.dark) Color(0xFF151519) else p.flatFill)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AsyncImage(
                model = centerImage,
                contentDescription = centerName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(CircleShape).border(2.dp, p.accentA, CircleShape)
            )
            Column {
                Text(centerName, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("${nodes.size} Connected Characters", color = p.textMuted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(nodes.take(20)) { node ->
                Column(
                    modifier = Modifier
                        .width(106.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (p.dark) Color(0xFF1E1E24) else Color.White)
                        .then(
                            if (node.characterId != null) Modifier.mochyPress { onCharacterClick(node.characterId) }
                            else Modifier
                        )
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AsyncImage(
                        model = node.imageUrl,
                        contentDescription = node.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF27272F))
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(node.name, color = p.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(node.relationType, color = p.accentA, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun CharacterIdCardDialog(
    dossier: CharacterDossier,
    p: HomePalette,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(if (p.dark) Color(0xFF111116) else Color(0xFF181820))
                .border(BorderStroke(1.5.dp, p.accentA.copy(alpha = 0.7f)), RoundedCornerShape(24.dp))
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ZENKAI ID CARD", color = p.accentA, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                Icon(Icons.Default.Verified, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = dossier.imageUrl,
                    contentDescription = dossier.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(84.dp).clip(RoundedCornerShape(16.dp)).border(1.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(dossier.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
                    if (!dossier.nativeName.isNullOrBlank()) {
                        Text(dossier.nativeName, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = dossier.appearances.firstOrNull()?.title ?: "Anime Universe",
                        color = p.accentA,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("ID #${dossier.id} • ${dossier.favourites} Favs", color = Color.White.copy(alpha = 0.65f), fontSize = 10.5.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IdStatPill("GENDER", dossier.gender ?: "Unknown")
                IdStatPill("AGE", dossier.age ?: "Unknown")
                IdStatPill("TIER", dossier.powerStats.tierLabel)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .mochyPress { onDismiss() }
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Close", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .mochyPress {
                            val summary = buildString {
                                appendLine("ZENKAI CHARACTER ID: ${dossier.name}")
                                dossier.appearances.firstOrNull()?.let { appendLine("Series: ${it.title}") }
                                appendLine("Gender: ${dossier.gender ?: "Unknown"} | Age: ${dossier.age ?: "Unknown"}")
                                appendLine("Power Tier (${dossier.powerStats.origin.label}): ${dossier.powerStats.tierLabel}")
                                dossier.siteUrl?.let { appendLine("Source: $it") }
                            }
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, summary)
                            }
                            ctx.startActivity(Intent.createChooser(share, "Share Character ID"))
                        }
                        .clip(CircleShape)
                        .background(p.accentA)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val onAccent = if (p.accentA.luminance() > 0.55f) Color(0xFF0A0A0D) else Color.White
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = onAccent, modifier = Modifier.size(14.dp))
                        Text("Share ID", color = onAccent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.IdStatPill(label: String, value: String) {
    Column(
        modifier = Modifier
            .weight(1f)
            .padding(horizontal = 3.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(vertical = 7.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = Color.White.copy(alpha = 0.55f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(value, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}
