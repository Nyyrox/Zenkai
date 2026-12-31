package com.nyyrox.aniverse.ui.screens.character

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.character.CharacterIntelligenceRepository
import com.nyyrox.aniverse.data.character.CharacterSummary
import com.nyyrox.aniverse.data.community.HubBattlePoll
import com.nyyrox.aniverse.data.community.HubRepository
import com.nyyrox.aniverse.data.supabase.SupabaseRepository
import com.nyyrox.aniverse.ui.screens.rememberHomePalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimeBattleScreen(
    onBack: () -> Unit,
    onOpenHub: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val p = rememberHomePalette()
    val scope = rememberCoroutineScope()
    val token = remember(ctx) { SupabaseRepository().getAuthToken().orEmpty() }

    var searchMode by remember { mutableIntStateOf(0) } // 0 = By Character, 1 = Chars From Anime, 2 = Anime vs Anime
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var charResults by remember { mutableStateOf<List<CharacterSummary>>(emptyList()) }
    var showResults by remember { mutableStateOf<List<CharacterIntelligenceRepository.AnimeShowOption>>(emptyList()) }
    var selectedShow by remember { mutableStateOf<CharacterIntelligenceRepository.AnimeShowOption?>(null) }

    var fighters by remember { mutableStateOf<List<CharacterSummary>>(emptyList()) }
    var threadTitle by remember { mutableStateOf("") }
    var threadNote by remember { mutableStateOf("") }
    var posting by remember { mutableStateOf(false) }
    var postedPostId by remember { mutableStateOf<Long?>(null) }
    var pollState by remember { mutableStateOf<HubBattlePoll?>(null) }

    // Keep default title synced unless user customized it
    LaunchedEffect(fighters) {
        if (fighters.size >= 2) {
            val prefix = if (fighters.all { it.id < 0 }) "Which anime wins?" else "Who would win?"
            threadTitle = "$prefix ${fighters.joinToString(" vs ") { it.name }}"
        }
    }

    LaunchedEffect(query, searchMode) {
        if (query.isNotBlank()) delay(320)
        searching = true
        when (searchMode) {
            0 -> {
                charResults = CharacterIntelligenceRepository.searchCharacters(query = query, perPage = 20)
            }
            1 -> {
                showResults = if (query.isNotBlank()) CharacterIntelligenceRepository.searchAnimeShows(query) else emptyList()
            }
            2 -> {
                showResults = CharacterIntelligenceRepository.searchAnimeShows(query.ifBlank { "Jujutsu" })
            }
        }
        searching = false
    }

    val hairline = p.text.copy(alpha = 0.12f)
    val glassSurface = if (p.dark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.03f)
    val onAccent = if (p.accentA.luminance() > 0.55f) Color(0xFF0A0A0D) else Color.White

    Scaffold(
        containerColor = p.bg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = p.text)
                    }
                },
                title = {
                    Column {
                        Text("Anime Battle Thread", color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Pick 2–4 fighters", color = p.textMuted, fontSize = 12.sp)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Sticky 4-slot avatar row
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                color = glassSurface,
                border = BorderStroke(1.dp, hairline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (slotIdx in 0 until 4) {
                        val f = fighters.getOrNull(slotIdx)
                        Box(
                            modifier = Modifier.size(52.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, if (f != null) p.accentA else hairline, CircleShape)
                                    .background(Color.White.copy(alpha = 0.03f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (f == null) {
                                    Text("${slotIdx + 1}", color = p.textMuted.copy(alpha = 0.5f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            androidx.compose.animation.AnimatedVisibility(
                                visible = f != null,
                                enter = scaleIn(tween(240)),
                                exit = scaleOut(tween(180))
                            ) {
                                if (f != null) {
                                    Box(Modifier.size(50.dp).clickable { fighters = fighters.filterNot { it.id == f.id } }) {
                                        AsyncImage(
                                            model = f.imageUrl,
                                            contentDescription = f.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(46.dp).align(Alignment.Center).clip(CircleShape)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .align(Alignment.TopEnd)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.78f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(11.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 80.dp)
            ) {
            // 1. Selected Fighters (2 to 4)
            item("selected_fighters") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = glassSurface,
                    border = BorderStroke(1.dp, hairline)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Selected Fighters (${fighters.size}/4)", color = p.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            if (fighters.isNotEmpty()) {
                                TextButton(onClick = { fighters = emptyList(); postedPostId = null }) {
                                    Text("Clear", color = p.accentA, fontSize = 12.sp)
                                }
                            }
                        }
                        if (fighters.isEmpty()) {
                            Text("Search a character or pick an anime show below to add 2, 3, or 4 fighters.", color = p.textMuted, fontSize = 12.5.sp)
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(fighters, key = { it.id }) { f ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.Transparent,
                                        border = BorderStroke(1.dp, p.accentA.copy(alpha = 0.45f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            AsyncImage(
                                                model = f.imageUrl,
                                                contentDescription = f.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(32.dp).clip(CircleShape)
                                            )
                                            Text(f.name, color = p.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Remove",
                                                tint = p.textMuted,
                                                modifier = Modifier.size(16.dp).clickable { fighters = fighters.filterNot { it.id == f.id } }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Post Thread & Live 1-Vote Poll Card (when >= 2 fighters)
            if (fighters.size >= 2) {
                item("post_composer") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = glassSurface,
                        border = BorderStroke(1.dp, hairline)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = threadTitle,
                                onValueChange = { threadTitle = it },
                                label = { Text("Battle Thread Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = p.accentA,
                                    unfocusedBorderColor = hairline,
                                    focusedTextColor = p.text,
                                    unfocusedTextColor = p.text,
                                    focusedLabelColor = p.accentA,
                                    unfocusedLabelColor = p.textMuted
                                )
                            )
                            OutlinedTextField(
                                value = threadNote,
                                onValueChange = { threadNote = it },
                                label = { Text("Rules / Scenario (optional)") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = p.accentA,
                                    unfocusedBorderColor = hairline,
                                    focusedTextColor = p.text,
                                    unfocusedTextColor = p.text,
                                    focusedLabelColor = p.accentA,
                                    unfocusedLabelColor = p.textMuted
                                )
                            )

                            if (postedPostId == null) {
                                FilledTonalButton(
                                    onClick = {
                                        if (token.isBlank()) {
                                            Toast.makeText(ctx, "Sign in to post a battle thread", Toast.LENGTH_SHORT).show()
                                            return@FilledTonalButton
                                        }
                                        if (posting) return@FilledTonalButton
                                        posting = true
                                        scope.launch {
                                            val pollArr = JSONArray().apply {
                                                fighters.forEach { f ->
                                                    put(
                                                        JSONObject()
                                                            .put("id", f.id)
                                                            .put("name", f.name)
                                                            .put("anime", f.primaryAnime ?: "")
                                                            .put("image", f.imageUrl ?: "")
                                                    )
                                                }
                                            }
                                            val fullBody = "[BATTLE_POLL:$pollArr]\n${threadNote.trim().ifBlank { "Vote once for who wins this matchup!" }}"
                                            val res = HubRepository.createPostWithResult(
                                                token = token,
                                                tag = "Battle",
                                                title = threadTitle.ifBlank { "Who would win?" },
                                                body = fullBody,
                                                mediaUrls = emptyList(),
                                                animeTitle = fighters.firstOrNull()?.primaryAnime
                                            )
                                            posting = false
                                            res.onSuccess { post ->
                                                postedPostId = post.id
                                                pollState = HubRepository.fetchBattlePoll(post.id, token)
                                                Toast.makeText(ctx, "Battle thread posted! Vote below.", Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                Toast.makeText(ctx, err.message ?: "Failed to post thread", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    enabled = fighters.size >= 2 && !posting,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = p.accentA,
                                        contentColor = onAccent,
                                        disabledContainerColor = glassSurface,
                                        disabledContentColor = p.textMuted
                                    ),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text(if (posting) "Posting..." else "Post", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                // Live 1-Vote-Per-User Poll right after posting
                                val pid = postedPostId!!
                                val poll = pollState ?: HubBattlePoll()
                                val totalVotes = poll.counts.values.sum()
                                Text("Posted! Cast your vote (1 vote per user):", color = p.accentA, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                fighters.forEachIndexed { idx, f ->
                                    val votes = poll.counts[idx] ?: 0
                                    val pct = if (totalVotes > 0) (votes * 100 / totalVotes) else 0
                                    val votedThis = poll.myVote == idx
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (votedThis) p.accentA.copy(alpha = 0.14f) else Color.Transparent,
                                        border = BorderStroke(1.dp, if (votedThis) p.accentA else hairline),
                                        modifier = Modifier.fillMaxWidth().clickable(enabled = poll.myVote == null) {
                                            scope.launch {
                                                pollState = HubRepository.voteBattlePoll(pid, idx, token) ?: pollState
                                            }
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                AsyncImage(model = f.imageUrl, contentDescription = f.name, contentScale = ContentScale.Crop, modifier = Modifier.size(32.dp).clip(CircleShape))
                                                Text(f.name, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (poll.myVote != null) {
                                                    Text("$pct% ($votes)", color = if (votedThis) p.accentA else p.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                } else {
                                                    Icon(Icons.Default.HowToVote, contentDescription = "Vote", tint = p.textMuted, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                                TextButton(onClick = onOpenHub, modifier = Modifier.align(Alignment.End)) {
                                    Text("View in Community Hub →", color = p.accentA)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Search Mode Chips (By Character, From Anime, or Anime vs Anime)
            item("search_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = searchMode == 0,
                                onClick = { searchMode = 0; selectedShow = null },
                                label = { Text("Search Character") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = searchMode == 1,
                                onClick = { searchMode = 1 },
                                label = { Text("Characters by Anime") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = searchMode == 2,
                                onClick = { searchMode = 2; selectedShow = null },
                                label = { Text("Anime vs Anime") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = p.textMuted) },
                        placeholder = {
                            Text(
                                when (searchMode) {
                                    0 -> "Search character"
                                    1 -> "Search anime to pick its characters"
                                    else -> "Search anime show"
                                },
                                color = p.textMuted
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = p.accentA,
                            unfocusedBorderColor = hairline,
                            focusedTextColor = p.text,
                            unfocusedTextColor = p.text
                        )
                    )
                }
            }

            // 4. Show Chips when in Characters-by-Anime mode
            if (searchMode == 1 && showResults.isNotEmpty()) {
                item("show_chips") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(showResults, key = { it.id }) { show ->
                            val isSel = selectedShow?.id == show.id
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedShow = show
                                    searching = true
                                    scope.launch {
                                        charResults = CharacterIntelligenceRepository.loadAnimeCharacters(show.id)
                                        searching = false
                                    }
                                },
                                label = { Text(show.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            }

            // 5. Picker Results (Shows in mode 2, Characters in modes 0 & 1)
            if (searching) {
                item("loading") {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = p.accentA, strokeWidth = 2.5.dp)
                    }
                }
            } else if (searchMode == 2) {
                items(showResults, key = { "show_${it.id}" }) { show ->
                    val battleId = -show.id
                    val alreadyAdded = fighters.any { it.id == battleId }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (alreadyAdded) p.accentA.copy(alpha = 0.08f) else Color.Transparent,
                        border = BorderStroke(1.dp, if (alreadyAdded) p.accentA.copy(alpha = 0.5f) else hairline),
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (alreadyAdded) {
                                fighters = fighters.filterNot { it.id == battleId }
                            } else if (fighters.size < 4) {
                                fighters = fighters + CharacterSummary(
                                    id = battleId,
                                    name = show.title,
                                    imageUrl = show.coverUrl,
                                    primaryAnime = show.year?.toString()
                                )
                            } else {
                                Toast.makeText(ctx, "Max 4 contenders per battle", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = show.coverUrl,
                                contentDescription = show.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(width = 44.dp, height = 60.dp).clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(show.title, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (show.year != null) {
                                    Text("${show.year}", color = p.textMuted, fontSize = 11.5.sp)
                                }
                            }
                            Icon(
                                imageVector = if (alreadyAdded) Icons.Default.Check else Icons.Default.Add,
                                contentDescription = null,
                                tint = if (alreadyAdded) p.accentA else p.textMuted
                            )
                        }
                    }
                }
            } else {
                items(charResults, key = { it.id }) { ch ->
                    val alreadyAdded = fighters.any { it.id == ch.id }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (alreadyAdded) p.accentA.copy(alpha = 0.08f) else Color.Transparent,
                        border = BorderStroke(1.dp, if (alreadyAdded) p.accentA.copy(alpha = 0.5f) else hairline),
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (alreadyAdded) {
                                fighters = fighters.filterNot { it.id == ch.id }
                            } else if (fighters.size < 4) {
                                fighters = fighters + ch
                            } else {
                                Toast.makeText(ctx, "Max 4 characters per battle", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = ch.imageUrl,
                                contentDescription = ch.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(46.dp).clip(CircleShape)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.name, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (!ch.primaryAnime.isNullOrBlank()) {
                                    Text(ch.primaryAnime, color = p.textMuted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Icon(
                                imageVector = if (alreadyAdded) Icons.Default.Check else Icons.Default.Add,
                                contentDescription = null,
                                tint = if (alreadyAdded) p.accentA else p.textMuted
                            )
                        }
                    }
                }
            }
        }
        }
    }
}
