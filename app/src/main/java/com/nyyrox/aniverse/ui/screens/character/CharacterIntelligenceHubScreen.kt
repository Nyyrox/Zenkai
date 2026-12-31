package com.nyyrox.aniverse.ui.screens.character

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.character.CharacterIntelligenceRepository
import com.nyyrox.aniverse.data.character.CharacterSummary
import com.nyyrox.aniverse.ui.screens.rememberHomePalette
import com.nyyrox.aniverse.ui.theme.mochyPress
import kotlinx.coroutines.delay

@Composable
fun CharacterIntelligenceHubScreen(
    onBack: () -> Unit,
    onOpenCharacter: (Int) -> Unit,
    onOpenBattle: (Int, Int) -> Unit
) {
    val ctx = LocalContext.current
    val p = rememberHomePalette()

    LaunchedEffect(Unit) { CharacterIntelligenceRepository.init(ctx) }

    val favorites by CharacterIntelligenceRepository.favorites.collectAsState()
    val spoilerShield by CharacterIntelligenceRepository.spoilerShield.collectAsState()
    val slotA by CharacterIntelligenceRepository.compareSlotA.collectAsState()
    val slotB by CharacterIntelligenceRepository.compareSlotB.collectAsState()

    var query by remember { mutableStateOf("") }
    var genderFilter by remember { mutableStateOf("All") }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Leaderboard/Discover, 1 = Favorites
    var loading by remember { mutableStateOf(true) }
    var characters by remember { mutableStateOf<List<CharacterSummary>>(emptyList()) }

    LaunchedEffect(query, genderFilter) {
        if (query.isNotBlank()) delay(350)
        loading = true
        characters = CharacterIntelligenceRepository.searchCharacters(
            query = query,
            perPage = 30,
            sort = "FAVOURITES_DESC",
            genderFilter = genderFilter
        )
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (p.dark) Color(0xFF1A1A20) else p.flatFill)
                    .mochyPress { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = p.text, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Character Intelligence", color = p.text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Canon Wiki • Power Radar • AI Dossier", color = p.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            // Compact Material 3 Spoiler FilterChip
            val onAccent = if (p.accentA.luminance() > 0.55f) Color(0xFF0A0A0D) else Color.White
            FilterChip(
                selected = spoilerShield,
                onClick = { CharacterIntelligenceRepository.setSpoilerShield(ctx, !spoilerShield) },
                label = {
                    Text(
                        text = if (spoilerShield) "Shield" else "Spoilers",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (spoilerShield) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = "Spoiler Shield",
                        modifier = Modifier.size(14.dp)
                    )
                },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = p.accentA,
                    selectedLabelColor = onAccent,
                    selectedLeadingIconColor = onAccent,
                    containerColor = if (p.dark) Color(0xFF1A1A20) else p.flatFill,
                    labelColor = p.textMuted,
                    iconColor = p.textMuted
                ),
                border = null
            )
        }

        // Search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (p.dark) Color(0xFF17171C) else p.flatFill)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = p.text, fontSize = 14.sp),
                cursorBrush = SolidColor(p.accentA),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("Search any anime/manga character...", color = p.textMuted, fontSize = 13.5.sp)
                    inner()
                }
            )
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Clear",
                    tint = p.textMuted,
                    modifier = Modifier.size(17.dp).mochyPress { query = "" }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Filter & Mode Pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listOf("All", "Male", "Female", "Non-binary")) { g ->
                val sel = genderFilter == g
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (sel) p.accentA else (if (p.dark) Color(0xFF1A1A20) else p.flatFill))
                        .mochyPress { genderFilter = g }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    val onAccentChip = if (p.accentA.luminance() > 0.55f) Color(0xFF0A0A0D) else Color.White
                    Text(g, color = if (sel) onAccentChip else p.textMuted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            item {
                val sel = activeTab == 1
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (sel) Color(0xFF34D399).copy(alpha = 0.2f) else (if (p.dark) Color(0xFF1A1A20) else p.flatFill))
                        .mochyPress { activeTab = if (activeTab == 1) 0 else 1 }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = if (sel) Color(0xFF34D399) else p.textMuted, modifier = Modifier.size(12.dp))
                        Text("Collection (${favorites.size})", color = if (sel) Color(0xFF34D399) else p.textMuted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        val onAccent = if (p.accentA.luminance() > 0.55f) Color(0xFF0A0A0D) else Color.White
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 148.dp)
        ) {
            val listToShow = if (activeTab == 1) favorites else characters

            item("section_title") {
                Text(
                    text = when {
                        activeTab == 1 -> "Saved Character Collection"
                        query.isNotBlank() -> "Search Results (${listToShow.size})"
                        else -> "Global Character Leaderboard"
                    },
                    color = p.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            if (loading && activeTab == 0) {
                items(6, key = { "skel_$it" }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 5.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (p.dark) Color(0xFF16161B) else p.flatFill)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF23232A)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.fillMaxWidth(0.55f).height(14.dp).clip(CircleShape).background(Color(0xFF23232A)))
                            Box(Modifier.fillMaxWidth(0.35f).height(11.dp).clip(CircleShape).background(Color(0xFF23232A)))
                        }
                    }
                }
            } else if (listToShow.isEmpty()) {
                item("empty") {
                    Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (activeTab == 1) "No characters saved yet. Tap ♥ on any character." else "No matching characters found.",
                            color = p.textMuted,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                itemsIndexed(listToShow, key = { idx, c -> "${activeTab}_${c.id}_$idx" }) { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 5.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (p.dark) Color(0xFF16161B) else p.flatFill)
                            .mochyPress { onOpenCharacter(item.id) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeTab == 0 && query.isBlank()) {
                            Text(
                                text = "#${idx + 1}",
                                color = if (idx < 3) p.accentA else p.textMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.width(34.dp)
                            )
                        }
                        AsyncImage(
                            model = item.imageUrl,
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF23232A))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, color = p.text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!item.primaryAnime.isNullOrBlank()) {
                                Text(item.primaryAnime, color = p.accentA, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (item.favourites > 0) {
                                    Text("${item.favourites} favs", color = p.textMuted, fontSize = 11.sp)
                                }
                                if (!item.gender.isNullOrBlank()) {
                                    Text("• ${item.gender}", color = p.textMuted, fontSize = 11.sp)
                                }
                            }
                        }
                        // Quick Compare A/B buttons
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            SlotMiniBtn("A", slotA?.id == item.id, p) {
                                CharacterIntelligenceRepository.setCompareSlot(ctx, 0, item)
                            }
                            SlotMiniBtn("B", slotB?.id == item.id, p) {
                                CharacterIntelligenceRepository.setCompareSlot(ctx, 1, item)
                            }
                        }
                    }
                }
            }
        }

        // Sticky Bottom Battle Bar (A & B slots + Swap + "Start battle")
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            shape = RoundedCornerShape(20.dp),
            color = if (p.dark) Color(0xF015151C) else Color(0xF5FFFFFF),
            border = BorderStroke(1.dp, p.accentA.copy(alpha = 0.35f)),
            shadowElevation = 8.dp
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompareSlotPill("Fighter A", slotA, p, Modifier.weight(1f)) {
                        slotA?.let { onOpenCharacter(it.id) }
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (p.dark) Color(0xFF24242C) else p.flatFill)
                            .mochyPress {
                                val oldA = slotA
                                val oldB = slotB
                                CharacterIntelligenceRepository.setCompareSlot(ctx, 0, oldB)
                                CharacterIntelligenceRepository.setCompareSlot(ctx, 1, oldA)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Swap", tint = p.text, modifier = Modifier.size(18.dp))
                    }
                    CompareSlotPill("Fighter B", slotB, p, Modifier.weight(1f)) {
                        slotB?.let { onOpenCharacter(it.id) }
                    }
                }
                Button(
                    onClick = {
                        if (slotA != null && slotB != null) {
                            onOpenBattle(slotA!!.id, slotB!!.id)
                        }
                    },
                    enabled = slotA != null && slotB != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = p.accentA,
                        contentColor = onAccent,
                        disabledContainerColor = if (p.dark) Color(0xFF24242C) else p.flatFill,
                        disabledContentColor = p.textMuted
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (slotA != null && slotB != null) "Start battle" else "Select Fighter A & B to start battle",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun CompareSlotPill(
    label: String,
    item: CharacterSummary?,
    p: com.nyyrox.aniverse.ui.screens.HomePalette,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (p.dark) Color(0xFF1F1F27) else Color.White)
            .mochyPress { onClick() }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (item != null) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(30.dp).clip(CircleShape)
            )
            Text(item.name, color = p.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Text("$label: Tap A/B below", color = p.textMuted, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
private fun SlotMiniBtn(label: String, active: Boolean, p: com.nyyrox.aniverse.ui.screens.HomePalette, onClick: () -> Unit) {
    val onAccent = if (p.accentA.luminance() > 0.55f) Color(0xFF0A0A0D) else Color.White
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (active) p.accentA else (if (p.dark) Color(0xFF24242C) else Color.White))
            .mochyPress { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) onAccent else p.textMuted, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
    }
}
