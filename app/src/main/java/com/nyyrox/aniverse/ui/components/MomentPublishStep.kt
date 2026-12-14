package com.nyyrox.aniverse.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

private val Accent = Color(0xFFF43F5E)
private val Field = Color(0xFF16161C)
private val Muted = Color(0xFF9CA3AF)

/** Second step of the studio: preview how the reel will look, caption it, publish. */
@Composable
fun MomentPublishStep(
    animeTitle: String,
    animeCover: String,
    episode: Int,
    startSec: Float,
    endSec: Float,
    positionSec: Float,
    previewing: Boolean,
    caption: String,
    spoiler: Boolean,
    nsfw: Boolean,
    showNsfwOption: Boolean,
    busy: Boolean,
    error: String?,
    onTogglePreview: () -> Unit,
    onCaption: (String) -> Unit,
    onSpoiler: (Boolean) -> Unit,
    onNsfw: (Boolean) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onPublish: () -> Unit
) {
    val length = (endSec - startSec).coerceAtLeast(0f)

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, enabled = !busy) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to trim", tint = Color.White)
        }
        Text("New moment", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        IconButton(onClick = onClose, enabled = !busy) {
            Icon(Icons.Default.Close, contentDescription = "Discard", tint = Muted)
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Reel preview
        Box(
            Modifier
                .width(112.dp)
                .height(199.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .clickable(onClick = onTogglePreview)
        ) {
            AsyncImage(
                model = animeCover,
                contentDescription = animeTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Icon(
                imageVector = if (previewing) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (previewing) "Pause preview" else "Play preview",
                tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(36.dp)
            )
            Text(
                text = when {
                    spoiler -> "Spoiler · tap to reveal"
                    caption.isBlank() -> "Your caption"
                    else -> caption
                },
                color = Color.White,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                    .padding(8.dp)
            )
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(animeTitle, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("Episode $episode · ${length.toInt()} sec", color = Muted, fontSize = 12.sp)
            LinearProgressIndicator(
                progress = {
                    if (previewing && length > 0f) ((positionSec - startSec) / length).coerceIn(0f, 1f) else 0f
                },
                color = Accent,
                trackColor = Field,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                if (previewing) "Looping your clip in the player above" else "Tap the preview to watch your clip",
                color = Muted,
                fontSize = 11.sp
            )
            Chip("Spoiler", spoiler, !busy) { onSpoiler(!spoiler) }
            if (showNsfwOption) Chip("18+", nsfw, !busy) { onNsfw(!nsfw) }
        }
    }

    OutlinedTextField(
        value = caption,
        onValueChange = { onCaption(it.take(MomentCaption.MAX_TEXT)) },
        enabled = !busy,
        placeholder = { Text("Say something about this scene", color = Color(0xFF71717A), fontSize = 13.sp) },
        supportingText = { Text("${caption.length}/${MomentCaption.MAX_TEXT}", color = Color(0xFF71717A), fontSize = 11.sp) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Accent,
            unfocusedBorderColor = Color(0xFF27272E)
        ),
        shape = RoundedCornerShape(12.dp),
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth()
    )

    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf("🔥", "😭", "💀", "🤯", "❤️", "⚡", "👑", "✨").forEach { emoji ->
            Text(
                emoji,
                fontSize = 18.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Field)
                    .clickable(enabled = !busy && caption.length + emoji.length <= MomentCaption.MAX_TEXT) {
                        onCaption(caption + emoji)
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }

    if (error != null) Text(error, color = Color(0xFFF87171), fontSize = 12.sp)

    Button(
        onClick = onPublish,
        enabled = !busy,
        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) {
        if (busy) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        } else {
            Text(if (error != null) "Try again" else "Publish moment", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text = if (selected) "✓ $label" else label,
        color = if (selected) Accent else Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) Color(0x33F43F5E) else Field)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}
