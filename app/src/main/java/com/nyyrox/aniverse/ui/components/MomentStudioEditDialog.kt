package com.nyyrox.aniverse.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.TagFaces
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.community.HubMoment

private fun fmtMomentMs(ms: Long): String {
    val total = (ms / 1000f).coerceAtLeast(0f)
    val m = (total / 60f).toInt()
    val s = (total % 60f).toInt()
    return "%02d:%02d".format(java.util.Locale.US, m, s)
}

@Composable
fun MomentStudioEditDialog(
    moment: HubMoment,
    isSaving: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (caption: String, isNsfw: Boolean, audio: String) -> Unit
) {
    val initialSpoiler = remember(moment.id) {
        moment.caption.contains("[Spoiler]", ignoreCase = true)
    }
    var caption by remember(moment.id) { mutableStateOf(moment.caption) }
    var isNsfw by remember(moment.id) { mutableStateOf(moment.isNsfw) }
    var isSpoiler by remember(moment.id) { mutableStateOf(initialSpoiler) }
    var audio by remember(moment.id) { mutableStateOf(if (moment.audio.equals("dub", true)) "dub" else "sub") }
    var showEmojiStrip by remember(moment.id) { mutableStateOf(true) }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF0E0E13)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header: Close + Moment Studio + Editing Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF18181F))
                                .clickable(enabled = !isSaving) { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Text("Moment Studio", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x2622C55E))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text("Editing", color = Color(0xFF4ADE80), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Anime summary bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF15151C))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!moment.animeCover.isNullOrBlank()) {
                        AsyncImage(
                            model = moment.animeCover,
                            contentDescription = moment.animeTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 42.dp, height = 56.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = moment.animeTitle,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "EP ${"%02d".format(moment.episode)} · ${fmtMomentMs(moment.startMs)} -> ${fmtMomentMs(moment.endMs)}",
                            color = Color(0xFFA1A1AA),
                            fontSize = 11.5.sp
                        )
                    }
                }

                // Make it yours
                Text("Make it yours", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (showEmojiStrip) Color(0x26F43F5E) else Color(0xFF15151C))
                            .border(1.dp, if (showEmojiStrip) Color(0xFFF43F5E) else Color(0xFF23232B), RoundedCornerShape(12.dp))
                            .clickable { showEmojiStrip = !showEmojiStrip }
                            .padding(10.dp)
                    ) {
                        Icon(Icons.Default.TagFaces, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.height(6.dp))
                        Text("Reaction", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Choose a vibe", color = Color(0xFF71717A), fontSize = 10.sp)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF15151C))
                            .border(1.dp, Color(0xFF23232B), RoundedCornerShape(12.dp))
                            .clickable { audio = if (audio == "sub") "dub" else "sub" }
                            .padding(10.dp)
                    ) {
                        Text(audio.uppercase(), color = Color(0xFFF43F5E), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(6.dp))
                        Text("Audio", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Tap to switch", color = Color(0xFF71717A), fontSize = 10.sp)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSpoiler) Color(0x26F59E0B) else Color(0xFF15151C))
                            .border(1.dp, if (isSpoiler) Color(0xFFF59E0B) else Color(0xFF23232B), RoundedCornerShape(12.dp))
                            .clickable {
                                isSpoiler = !isSpoiler
                                caption = if (isSpoiler) {
                                    if (!caption.contains("[Spoiler]", true)) ("[Spoiler] $caption").trim().take(200) else caption
                                } else {
                                    caption.replace(Regex("\\[Spoiler\\]\\s*", RegexOption.IGNORE_CASE), "")
                                }
                            }
                            .padding(10.dp)
                    ) {
                        Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = if (isSpoiler) Color(0xFFF59E0B) else Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.height(6.dp))
                        Text("Spoiler", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Protect viewers", color = Color(0xFF71717A), fontSize = 10.sp)
                    }
                }

                if (showEmojiStrip) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("😭", "🔥", "💀", "🤯", "❤️", "⚡", "👑", "✨").forEach { em ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF18181F))
                                    .clickable {
                                        if (caption.length + em.length <= 200) {
                                            caption = if (caption.isEmpty() || caption.endsWith(" ")) "$caption$em" else "$caption $em"
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(em, fontSize = 15.sp)
                            }
                        }
                    }
                }

                // Caption box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF15151C))
                        .border(1.dp, Color(0xFF23232B), RoundedCornerShape(14.dp))
                        .padding(10.dp)
                ) {
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it.take(200) },
                        placeholder = { Text("Write something... This scene was insane 😭", color = Color(0xFF71717A), fontSize = 13.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isNsfw) Color(0x33F43F5E) else Color(0xFF1E1E26))
                                .clickable { isNsfw = !isNsfw }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                if (isNsfw) "18+ NSFW" else "SFW",
                                color = if (isNsfw) Color(0xFFF43F5E) else Color(0xFFA1A1AA),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text("${caption.length}/200", color = Color(0xFF71717A), fontSize = 11.sp)
                    }
                }

                // Public post row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF15151C))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Public, contentDescription = null, tint = Color(0xFFA1A1AA), modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Public post", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Text("Visible in Zenkai Hub", color = Color(0xFF71717A), fontSize = 10.5.sp)
                    }
                }

                Button(
                    onClick = { onSave(caption.trim(), isNsfw, audio) },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF43F5E), contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Moment", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}
