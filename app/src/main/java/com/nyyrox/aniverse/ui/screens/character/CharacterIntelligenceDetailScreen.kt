package com.nyyrox.aniverse.ui.screens.character

import android.content.Intent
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.character.*
import com.nyyrox.aniverse.data.supabase.SupabaseRepository
import com.nyyrox.aniverse.ui.screens.rememberHomePalette
import com.nyyrox.aniverse.ui.theme.mochyPress
import kotlinx.coroutines.launch

@Composable
fun CharacterIntelligenceDetailScreen(
    characterId: Int,
    onBack: () -> Unit,
    onOpenCharacter: (Int) -> Unit,
    onOpenAnime: (Int) -> Unit,
    onOpenBattle: (Int, Int) -> Unit
) {
    val ctx = LocalContext.current
    val p = rememberHomePalette()
    val scope = rememberCoroutineScope()
    var token by remember(ctx) { mutableStateOf(SupabaseRepository().getAuthToken().orEmpty()) }

    LaunchedEffect(Unit) { CharacterIntelligenceRepository.init(ctx) }

    val favorites by CharacterIntelligenceRepository.favorites.collectAsState()
    val spoilerShield by CharacterIntelligenceRepository.spoilerShield.collectAsState()
    val slotA by CharacterIntelligenceRepository.compareSlotA.collectAsState()
    val slotB by CharacterIntelligenceRepository.compareSlotB.collectAsState()

    var loading by remember(characterId) { mutableStateOf(true) }
    var enriching by remember(characterId) { mutableStateOf(false) }
    var dossier by remember(characterId) { mutableStateOf<CharacterDossier?>(null) }
    var selectedTab by remember(characterId) { mutableIntStateOf(0) }
    var showIdCard by remember { mutableStateOf(false) }

    // AI Assistant state
    var aiQuestion by remember { mutableStateOf("") }
    var aiAnswering by remember { mutableStateOf(false) }
    var aiQaList by remember(characterId) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

    // Quiz state
    var quizAnswers by remember(characterId) { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var quizBest by remember(characterId) { mutableIntStateOf(CharacterIntelligenceRepository.getQuizBest(ctx, characterId)) }

    LaunchedEffect(characterId) {
        loading = true
        val hint = CharacterIntelligenceRepository.getQuickSummary(characterId)
        val loaded = CharacterIntelligenceRepository.loadCharacterDossierWithWebFallback(ctx, characterId, hint)
        dossier = loaded
        loading = false
        val validTok = SupabaseRepository().getValidAuthToken() ?: token
        token = validTok
        if (loaded != null && !loaded.aiEnriched && validTok.isNotBlank()) {
            enriching = true
            dossier = CharacterIntelligenceRepository.enrichWithZenkaAi(validTok, loaded)
            enriching = false
        }
    }

    val tabs = listOf("Wiki & Lore", "Power & Radar", "Mind & Quiz", "Network", "Media & AI")

    Box(modifier = Modifier.fillMaxSize().background(p.bg)) {
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = p.accentA)
            }
        } else if (dossier == null) {
            Column(
                modifier = Modifier.fillMaxSize().statusBarsPadding().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Character not found on AniList.", color = p.textMuted, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier.clip(CircleShape).background(p.accentA).mochyPress { onBack() }.padding(horizontal = 18.dp, vertical = 9.dp)
                ) {
                    Text("Go Back", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            val d = dossier!!
            val isFav = favorites.any { it.id == d.id }
            val summaryObj = remember(d) {
                CharacterSummary(
                    id = d.id,
                    malId = d.malId,
                    name = d.name,
                    nativeName = d.nativeName,
                    imageUrl = d.imageUrl,
                    favourites = d.favourites,
                    gender = d.gender,
                    primaryAnime = d.appearances.firstOrNull()?.title,
                    primaryAnimeId = d.appearances.firstOrNull()?.mediaId
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                // 1. Cinematic Hero Section
                item("hero") {
                    Box(modifier = Modifier.fillMaxWidth().height(295.dp)) {
                        AsyncImage(
                            model = d.bannerUrl ?: d.imageUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.45f),
                                        Color.Black.copy(alpha = 0.65f),
                                        p.bg
                                    )
                                )
                            )
                        )

                        // Top bar controls
                        Row(
                            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).mochyPress { onBack() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
                            }

                            val onAccent = if (p.accentA.luminance() > 0.55f) Color(0xFF0A0A0D) else Color.White
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Compact Spoiler chip
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 36.dp)
                                        .clip(CircleShape)
                                        .background(if (spoilerShield) p.accentA else Color.Black.copy(alpha = 0.55f))
                                        .mochyPress { CharacterIntelligenceRepository.setSpoilerShield(ctx, !spoilerShield) }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val chipFg = if (spoilerShield) onAccent else Color.White
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(if (spoilerShield) Icons.Default.Lock else Icons.Default.LockOpen, contentDescription = null, tint = chipFg, modifier = Modifier.size(13.dp))
                                        Text(if (spoilerShield) "Shield" else "Spoilers", color = chipFg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                // Favorite
                                Box(
                                    modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                                        .mochyPress { CharacterIntelligenceRepository.toggleFavorite(ctx, summaryObj) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        tint = if (isFav) Color(0xFFFF4D6D) else Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                // Share Profile
                                Box(
                                    modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                                        .mochyPress {
                                            val shareText = "${d.name} (${d.appearances.firstOrNull()?.title ?: "Anime"})\n" +
                                                "Favorites: ${d.favourites} | Power Tier: ${d.powerStats.tierLabel}\n" +
                                                (d.siteUrl ?: "")
                                            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, shareText)
                                            }, "Share Character"))
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.White, modifier = Modifier.size(17.dp))
                                }
                            }
                        }

                        // Portrait & Title
                        Row(
                            modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AsyncImage(
                                model = d.imageUrl,
                                contentDescription = d.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 96.dp, height = 132.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(2.dp, p.accentA.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(d.name, color = p.text, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
                                if (!d.nativeName.isNullOrBlank()) {
                                    Text(d.nativeName, color = p.textMuted, fontSize = 12.sp)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = d.appearances.firstOrNull()?.title ?: "Anime Character",
                                    color = p.accentA,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    InfoOriginBadge(InfoOriginTag.CANON)
                                    if (d.aiEnriched) InfoOriginBadge(InfoOriginTag.AI_ANALYZED)
                                }
                            }
                        }
                    }
                }

                // Quick Action Bar (AI Enrich, ID Card, Compare A/B, Battle)
                item("actions") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item("ai_enrich") {
                            val onAccentBtn = if (p.accentA.luminance() > 0.55f) Color(0xFF0A0A0D) else Color.White
                            Button(
                                onClick = {
                                    if (!enriching) {
                                        enriching = true
                                        scope.launch {
                                            val validTok = SupabaseRepository().getValidAuthToken() ?: token
                                            token = validTok
                                            dossier = CharacterIntelligenceRepository.enrichWithZenkaAi(validTok, d)
                                            enriching = false
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = p.accentA, contentColor = onAccentBtn),
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.heightIn(min = 38.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (enriching) "Analyzing..." else if (d.aiEnriched) "Re-Run AI Intel" else "AI Deep Analyze",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        item("id_card") {
                            ActionChip(Icons.Default.Badge, "ID Card", p) { showIdCard = true }
                        }
                        item("set_a") {
                            ActionChip(Icons.Default.CompareArrows, if (slotA?.id == d.id) "Fighter A ✓" else "Set Fighter A", p) {
                                CharacterIntelligenceRepository.setCompareSlot(ctx, 0, summaryObj)
                            }
                        }
                        item("set_b") {
                            ActionChip(Icons.Default.CompareArrows, if (slotB?.id == d.id) "Fighter B ✓" else "Set Fighter B", p) {
                                CharacterIntelligenceRepository.setCompareSlot(ctx, 1, summaryObj)
                            }
                        }
                        if (slotA != null && slotA?.id != d.id) {
                            item("vs_now") {
                                val shortName = slotA!!.name.split(" ").firstOrNull()?.take(14) ?: slotA!!.name.take(14)
                                ActionChip(Icons.Default.CompareArrows, "VS $shortName", p) {
                                    onOpenBattle(slotA!!.id, d.id)
                                }
                            }
                        }
                    }
                }

                // 5 Module Tabs
                item("tabs") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(tabs) { idx, label ->
                            val sel = selectedTab == idx
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) (if (p.dark) Color.White else Color(0xFF111116)) else (if (p.dark) Color(0xFF191920) else p.flatFill))
                                    .mochyPress { selectedTab = idx }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (sel) (if (p.dark) Color.Black else Color.White) else p.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // TAB CONTENT
                when (selectedTab) {
                    0 -> { // Wiki & Lore
                        item("wiki_meta") {
                            SectionCard("Personal Dossier", InfoOriginTag.CANON, p) {
                                MetaRow("Gender", d.gender ?: "Unknown", p)
                                MetaRow("Age", d.age ?: "Unknown", p)
                                MetaRow("Date of Birth", d.dateOfBirth ?: "Unknown", p)
                                MetaRow("Blood Type", d.bloodType ?: "Unknown", p)
                                MetaRow("AniList Favs", "${d.favourites}", p)
                                if (d.alternatives.isNotEmpty()) {
                                    MetaRow("Aliases", d.alternatives.joinToString(", "), p)
                                }
                            }
                        }
                        item("wiki_bio") {
                            SectionCard("Canon Biography", InfoOriginTag.CANON, p) {
                                if (d.bioSegments.isEmpty()) {
                                    Text("No official AniList biography available.", color = p.textMuted, fontSize = 13.sp)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        d.bioSegments.forEach { seg ->
                                            SpoilerProtectedBlock(seg.text, seg.isSpoiler, spoilerShield, p)
                                        }
                                    }
                                }
                            }
                        }
                        if (d.quotes.isNotEmpty()) {
                            item("quotes") {
                                SectionCard("Famous Quotes", InfoOriginTag.CANON, p) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        d.quotes.forEach { q ->
                                            Column(
                                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                                    .background(if (p.dark) Color(0xFF1F1F27) else Color.White).padding(12.dp)
                                            ) {
                                                Text("“${q.quote}”", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                                if (!q.context.isNullOrBlank()) {
                                                    Text("— ${q.context}", color = p.textMuted, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item("hidden_facts") {
                            SectionCard("Hidden Facts & Secret Dossier", InfoOriginTag.CANON, p) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    d.hiddenFacts.forEach { fact ->
                                        Column(
                                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                                .background(if (p.dark) Color(0xFF1F1F27) else Color.White).padding(12.dp)
                                        ) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(fact.title, color = p.accentA, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                InfoOriginBadge(fact.origin)
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            SpoilerProtectedBlock(fact.detail, fact.isSpoiler, spoilerShield, p)
                                            Text("Source: ${fact.sourceRef}", color = p.textMuted, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                        item("sources") {
                            SectionCard("Verified Sources & Accuracy Legend", InfoOriginTag.CANON, p) {
                                d.sourceReferences.forEach { s ->
                                    Text("• $s", color = p.textMuted, fontSize = 12.sp)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Canon badges indicate AniList/MAL documented data. AI-Estimated badges indicate analytical/theoretical estimates.",
                                    color = p.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    1 -> { // Power & Radar
                        item("radar") {
                            SectionCard("Interactive Power Radar", d.powerStats.origin, p) {
                                if (d.powerStats.axes.isEmpty()) {
                                    Text(
                                        "Power stats are not yet analyzed. Tap 'AI Deep Analyze' above to compute estimated 6-axis stats.",
                                        color = p.textMuted,
                                        fontSize = 12.5.sp
                                    )
                                } else {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Tier: ${d.powerStats.tierLabel}", color = p.accentA, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                        d.powerStats.overallScore?.let {
                                            Text("Power Index: $it / 100", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    PowerRadarChartCanvas(
                                        axes = d.powerStats.axes,
                                        accentA = p.accentA,
                                        gridColor = p.textMuted,
                                        labelColor = p.text
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    d.powerStats.axes.forEach { ax ->
                                        Column(Modifier.padding(vertical = 4.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(ax.label, color = p.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                Text("${ax.value ?: "Unknown"}/100", color = p.accentA, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                            if (ax.value != null) {
                                                LinearProgressIndicator(
                                                    progress = { ax.value / 100f },
                                                    color = p.accentA,
                                                    trackColor = p.textMuted.copy(alpha = 0.2f),
                                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                                                )
                                            }
                                            if (ax.note.isNotBlank()) {
                                                Text(ax.note, color = p.textMuted, fontSize = 10.5.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item("transforms") {
                            SectionCard("Transformations & Evolution", InfoOriginTag.CANON, p) {
                                if (d.transformations.isEmpty()) {
                                    Text("No transformations recorded yet. Run AI Deep Analyze for form breakdown.", color = p.textMuted, fontSize = 12.5.sp)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        d.transformations.forEach { tr ->
                                            Column(
                                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                                    .background(if (p.dark) Color(0xFF1F1F27) else Color.White).padding(12.dp)
                                            ) {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text(tr.name, color = p.text, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                                    InfoOriginBadge(tr.origin)
                                                }
                                                if (!tr.multiplierOrTier.isNullOrBlank()) {
                                                    Text(tr.multiplierOrTier, color = p.accentA, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                SpoilerProtectedBlock(tr.description, tr.isSpoiler, spoilerShield, p)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item("abilities") {
                            SectionCard("Skills, Powers & Abilities Library", InfoOriginTag.CANON, p) {
                                if (d.abilities.isEmpty()) {
                                    Text("No abilities extracted yet. Run AI Deep Analyze.", color = p.textMuted, fontSize = 12.5.sp)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        d.abilities.forEach { ab ->
                                            Column(
                                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                                    .background(if (p.dark) Color(0xFF1F1F27) else Color.White).padding(12.dp)
                                            ) {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text("${ab.name} • ${ab.category}", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                    InfoOriginBadge(ab.origin)
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                SpoilerProtectedBlock(ab.description, ab.isSpoiler, spoilerShield, p)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> { // Mind & Quiz
                        item("psychology") {
                            SectionCard("Psychological & Personality Analysis", d.psychology.origin, p) {
                                MetaRow("Archetype", d.psychology.archetype, p)
                                MetaRow("MBTI (Est.)", d.psychology.mbti, p)
                                MetaRow("Alignment", d.psychology.alignment, p)
                                MetaRow("Core Motivation", d.psychology.coreMotivation, p)
                                if (d.psychology.strengths.isNotEmpty()) {
                                    MetaRow("Strengths", d.psychology.strengths.joinToString(", "), p)
                                }
                                if (d.psychology.flaws.isNotEmpty()) {
                                    MetaRow("Flaws", d.psychology.flaws.joinToString(", "), p)
                                }
                                if (d.psychology.analysisSummary.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(d.psychology.analysisSummary, color = p.text, fontSize = 12.5.sp, lineHeight = 18.sp)
                                }
                            }
                        }
                        item("timeline") {
                            SectionCard("Character Life Timeline", InfoOriginTag.CANON, p) {
                                if (d.timeline.isEmpty()) {
                                    Text("Tap AI Deep Analyze to generate arc-by-arc timeline.", color = p.textMuted, fontSize = 12.5.sp)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        d.timeline.forEach { ev ->
                                            Column(
                                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                                    .background(if (p.dark) Color(0xFF1F1F27) else Color.White).padding(12.dp)
                                            ) {
                                                Text("${ev.eraOrArc} — ${ev.title}", color = p.accentA, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                                Spacer(Modifier.height(4.dp))
                                                SpoilerProtectedBlock(ev.summary, ev.isSpoiler, spoilerShield, p)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item("anime_vs_manga") {
                            SectionCard("Anime vs Manga Differences", InfoOriginTag.CANON, p) {
                                if (d.animeVsMangaDiffs.isEmpty()) {
                                    Text("No major adaptation differences noted yet.", color = p.textMuted, fontSize = 12.5.sp)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        d.animeVsMangaDiffs.forEach { diff ->
                                            Column(
                                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                                    .background(if (p.dark) Color(0xFF1F1F27) else Color.White).padding(12.dp)
                                            ) {
                                                Text(diff.topic, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                Spacer(Modifier.height(4.dp))
                                                SpoilerProtectedBlock("Anime: ${diff.animeVersion}\nManga: ${diff.mangaVersion}", diff.isSpoiler, spoilerShield, p)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item("quiz") {
                            SectionCard("Character Quiz & Trivia (Best: $quizBest/${d.quiz.size})", InfoOriginTag.CANON, p) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    d.quiz.forEachIndexed { qIdx, q ->
                                        Column {
                                            Text("${qIdx + 1}. ${q.question}", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.height(6.dp))
                                            q.options.forEachIndexed { oIdx, opt ->
                                                val chosen = quizAnswers[qIdx]
                                                val isChosen = chosen == oIdx
                                                val isCorrect = oIdx == q.correctIndex
                                                val bg = when {
                                                    chosen == null -> if (p.dark) Color(0xFF1F1F27) else Color.White
                                                    isCorrect -> Color(0xFF132A1E)
                                                    isChosen -> Color(0xFF2A181B)
                                                    else -> if (p.dark) Color(0xFF1F1F27) else Color.White
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 3.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(bg)
                                                        .mochyPress {
                                                            val next = quizAnswers + (qIdx to oIdx)
                                                            quizAnswers = next
                                                            val score = next.count { (qi, oi) -> d.quiz.getOrNull(qi)?.correctIndex == oi }
                                                            CharacterIntelligenceRepository.saveQuizBest(ctx, d.id, score)
                                                            quizBest = CharacterIntelligenceRepository.getQuizBest(ctx, d.id)
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                                ) {
                                                    Text(opt, color = p.text, fontSize = 12.sp)
                                                }
                                            }
                                            if (quizAnswers.containsKey(qIdx)) {
                                                Text(q.explanation, color = Color(0xFF34D399), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    3 -> { // Network & Universe
                        item("rel_graph") {
                            SectionCard("Interactive Relationship Network", InfoOriginTag.CANON, p) {
                                RelationshipNetworkStrip(
                                    centerName = d.name,
                                    centerImage = d.imageUrl,
                                    nodes = d.relationships,
                                    p = p,
                                    onCharacterClick = onOpenCharacter
                                )
                            }
                        }
                        item("orgs") {
                            SectionCard("Family Tree & Organization Explorer", InfoOriginTag.CANON, p) {
                                val grouped = d.relationships.groupBy { it.organization?.ifBlank { null } ?: it.relationType }
                                grouped.forEach { (group, members) ->
                                    Text("$group (${members.size})", color = p.accentA, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                                    members.take(8).forEach { m ->
                                        Text("• ${m.name}${if (m.note.isNotBlank()) " — ${m.note}" else ""}", color = p.text, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        item("appearances") {
                            SectionCard("Anime & Manga Appearance Tracker (${d.appearances.size})", InfoOriginTag.CANON, p) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    d.appearances.forEach { ap ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (p.dark) Color(0xFF1F1F27) else Color.White)
                                                .then(if (ap.type == "ANIME") Modifier.mochyPress { onOpenAnime(ap.mediaId) } else Modifier)
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = ap.coverUrl,
                                                contentDescription = ap.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(width = 44.dp, height = 60.dp).clip(RoundedCornerShape(8.dp))
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(ap.title, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${ap.type} • ${ap.format ?: ""} • ${ap.role ?: "Appear"}",
                                                    color = p.accentA,
                                                    fontSize = 11.sp
                                                )
                                                Text(
                                                    listOfNotNull(ap.year?.toString(), ap.episodesOrChapters?.let { "$it ${if (ap.type == "MANGA") "ch" else "ep"}" }, ap.score?.let { "$it%" }).joinToString(" • "),
                                                    color = p.textMuted,
                                                    fontSize = 10.5.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (d.universeConnections.isNotEmpty()) {
                            item("universe") {
                                SectionCard("Anime Universe Explorer", InfoOriginTag.CANON, p) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(d.universeConnections) { u ->
                                            Column(
                                                modifier = Modifier.width(116.dp).clip(RoundedCornerShape(12.dp))
                                                    .background(if (p.dark) Color(0xFF1F1F27) else Color.White)
                                                    .mochyPress { onOpenAnime(u.mediaId) }
                                                    .padding(8.dp)
                                            ) {
                                                AsyncImage(
                                                    model = u.coverUrl,
                                                    contentDescription = u.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(8.dp))
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Text(u.title, color = p.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(u.relationType, color = p.accentA, fontSize = 10.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    4 -> { // Media & AI
                        item("vas") {
                            SectionCard("Voice Actor Database (${d.voiceActors.size})", InfoOriginTag.CANON, p) {
                                if (d.voiceActors.isEmpty()) {
                                    Text("No voice actors listed on AniList.", color = p.textMuted, fontSize = 12.5.sp)
                                } else {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(d.voiceActors) { va ->
                                            Column(
                                                modifier = Modifier.width(104.dp).clip(RoundedCornerShape(12.dp))
                                                    .background(if (p.dark) Color(0xFF1F1F27) else Color.White).padding(8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                AsyncImage(
                                                    model = va.imageUrl,
                                                    contentDescription = va.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(56.dp).clip(CircleShape)
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Text(va.name, color = p.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(va.language, color = p.accentA, fontSize = 10.sp, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item("gallery") {
                            SectionCard("Character Gallery & Artwork (${d.galleryUrls.size})", InfoOriginTag.CANON, p) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(d.galleryUrls) { url ->
                                        AsyncImage(
                                            model = url,
                                            contentDescription = d.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(width = 130.dp, height = 180.dp).clip(RoundedCornerShape(14.dp))
                                        )
                                    }
                                }
                            }
                        }
                        item("ai_assistant") {
                            SectionCard("AI Character Assistant", InfoOriginTag.AI_ANALYZED, p) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    aiQaList.forEach { (q, a) ->
                                        Column(
                                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                                .background(if (p.dark) Color(0xFF1F1F27) else Color.White).padding(10.dp)
                                        ) {
                                            Text("You: $q", color = p.accentA, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.height(4.dp))
                                            Text(a, color = p.text, fontSize = 12.5.sp, lineHeight = 18.sp)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                            .background(if (p.dark) Color(0xFF1F1F27) else Color.White)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BasicTextField(
                                            value = aiQuestion,
                                            onValueChange = { aiQuestion = it },
                                            singleLine = true,
                                            textStyle = TextStyle(color = p.text, fontSize = 13.sp),
                                            cursorBrush = SolidColor(p.accentA),
                                            modifier = Modifier.weight(1f),
                                            decorationBox = { inner ->
                                                if (aiQuestion.isEmpty()) Text("Ask anything about ${d.name}...", color = p.textMuted, fontSize = 12.5.sp)
                                                inner()
                                            }
                                        )
                                        Box(
                                            modifier = Modifier.size(32.dp).clip(CircleShape).background(p.accentA)
                                                .mochyPress {
                                                    val q = aiQuestion.trim()
                                                    if (q.isNotEmpty() && !aiAnswering) {
                                                        aiQuestion = ""
                                                        aiAnswering = true
                                                        scope.launch {
                                                            val ans = CharacterIntelligenceRepository.askCharacterAssistant(token, d, q)
                                                            aiQaList = aiQaList + (q to ans)
                                                            aiAnswering = false
                                                        }
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val onAccentSend = if (p.accentA.luminance() > 0.55f) Color(0xFF0A0A0D) else Color.White
                                            if (aiAnswering) CircularProgressIndicator(color = onAccentSend, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                            else Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Ask", tint = onAccentSend, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showIdCard) {
                CharacterIdCardDialog(dossier = d, p = p, onDismiss = { showIdCard = false })
            }
        }
    }
}

@Composable
private fun ActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    p: com.nyyrox.aniverse.ui.screens.HomePalette,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (p.dark) Color(0xFF1A1A22) else p.flatFill)
            .mochyPress { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, contentDescription = null, tint = p.text, modifier = Modifier.size(14.dp))
            Text(label, color = p.text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    origin: InfoOriginTag,
    p: com.nyyrox.aniverse.ui.screens.HomePalette,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (p.dark) Color(0xFF141419) else p.flatFill)
            .padding(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            InfoOriginBadge(origin)
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun MetaRow(label: String, value: String, p: com.nyyrox.aniverse.ui.screens.HomePalette) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = p.textMuted, fontSize = 12.sp)
        Text(value, color = p.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
