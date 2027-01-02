package com.nyyrox.aniverse.ui.screens.character

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.character.*
import com.nyyrox.aniverse.data.movie.MovieRepository
import com.nyyrox.aniverse.data.supabase.SupabaseRepository
import com.nyyrox.aniverse.ui.screens.rememberHomePalette
import com.nyyrox.aniverse.ui.theme.mochyPress
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private enum class BattleStage { ARENA_LOADING, ARENA_FIGHT, REPORT, ERROR }

@Composable
fun CharacterBattleScreen(
    charIdA: Int,
    charIdB: Int,
    onBack: () -> Unit,
    onOpenCharacter: (Int) -> Unit
) {
    val ctx = LocalContext.current
    val p = rememberHomePalette()
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val onAccent = if (p.accentA.luminance() > 0.55f) Color(0xFF0A0A0D) else Color.White
    val accentB = Color(0xFF38BDF8)

    val reduceMotion = remember(ctx) {
        runCatching {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }

    var isScreenVisible by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, ev ->
            isScreenVisible = ev.targetState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    var swapIds by remember(charIdA, charIdB) { mutableStateOf(charIdA to charIdB) }
    var runKey by remember { mutableIntStateOf(0) }
    var stage by remember { mutableStateOf(BattleStage.ARENA_LOADING) }
    var token by remember { mutableStateOf("") }
    var quickA by remember(swapIds) { mutableStateOf(CharacterIntelligenceRepository.getQuickSummary(swapIds.first)) }
    var quickB by remember(swapIds) { mutableStateOf(CharacterIntelligenceRepository.getQuickSummary(swapIds.second)) }
    var dossierA by remember { mutableStateOf<CharacterDossier?>(null) }
    var dossierB by remember { mutableStateOf<CharacterDossier?>(null) }
    var backdropA by remember { mutableStateOf<String?>(null) }
    var backdropB by remember { mutableStateOf<String?>(null) }
    var simResult by remember { mutableStateOf<BattleSimulationResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var enriching by remember { mutableStateOf(false) }
    var reportTab by remember { mutableIntStateOf(0) } // 0=Verdict, 1=Stats, 2=Abilities, 3=Fight

    // Arena playback states
    var hpA by remember { mutableIntStateOf(100) }
    var hpB by remember { mutableIntStateOf(100) }
    var activeAttackLabel by remember { mutableStateOf("") }
    var activeRoundIdx by remember { mutableIntStateOf(-1) }
    var koState by remember { mutableStateOf<String?>(null) } // null, "A", "B", "DRAW"
    var flashAlpha by remember { mutableFloatStateOf(0f) }
    val lungeA = remember { Animatable(0f) }
    val lungeB = remember { Animatable(0f) }
    val shakeX = remember { Animatable(0f) }

    BackHandler {
        stage = BattleStage.REPORT
        onBack()
    }

    LaunchedEffect(swapIds, runKey) {
        stage = BattleStage.ARENA_LOADING
        errorMsg = null
        hpA = 100
        hpB = 100
        koState = null
        activeAttackLabel = ""
        activeRoundIdx = -1

        CharacterIntelligenceRepository.init(ctx)
        val repo = SupabaseRepository()
        val tok = repo.getValidAuthToken() ?: repo.getAuthToken().orEmpty()
        token = tok

        val loadedDossiers = withTimeoutOrNull(30_000L) {
            val dA = async { CharacterIntelligenceRepository.loadCharacterDossierWithWebFallback(ctx, swapIds.first, quickA) }
            val dB = async { CharacterIntelligenceRepository.loadCharacterDossierWithWebFallback(ctx, swapIds.second, quickB) }
            dA.await() to dB.await()
        }

        var a = loadedDossiers?.first
        var b = loadedDossiers?.second
        if (a == null || b == null) {
            errorMsg = "Could not load both fighters. Check your connection and retry."
            stage = BattleStage.ERROR
            return@LaunchedEffect
        }
        // Show both fighter images & names immediately in the Arena while AI analysis runs
        dossierA = a
        dossierB = b

        // Fetch TMDB show backdrops in background
        launch {
            a!!.appearances.firstOrNull()?.title?.let { t ->
                val hit = MovieRepository.search(t, "multi").firstOrNull()
                if (hit != null) backdropA = MovieRepository.getDetails(hit.id, hit.type)?.backdropUrl
            }
        }
        launch {
            b!!.appearances.firstOrNull()?.title?.let { t ->
                val hit = MovieRepository.search(t, "multi").firstOrNull()
                if (hit != null) backdropB = MovieRepository.getDetails(hit.id, hit.type)?.backdropUrl
            }
        }

        if (tok.isNotBlank() && (!a.aiEnriched || !b.aiEnriched)) {
            val enrichedPair = withTimeoutOrNull(60_000L) {
                val eA = async { if (!a!!.aiEnriched) CharacterIntelligenceRepository.enrichWithZenkaAi(tok, a!!) else a!! }
                val eB = async { if (!b!!.aiEnriched) CharacterIntelligenceRepository.enrichWithZenkaAi(tok, b!!) else b!! }
                eA.await() to eB.await()
            }
            if (enrichedPair != null) {
                a = enrichedPair.first
                b = enrichedPair.second
                dossierA = a
                dossierB = b
            }
        }

        val sim = withTimeoutOrNull(45_000L) {
            CharacterIntelligenceRepository.simulateBattle(tok, a!!, b!!)
        }
        if (sim == null) {
            errorMsg = "Battle simulation timed out. Retry to run again."
            stage = BattleStage.ERROR
            return@LaunchedEffect
        }
        simResult = sim

        if (!sim.hasStats) {
            stage = BattleStage.REPORT
            return@LaunchedEffect
        }

        // VS Impact Flash + Haptic
        if (!reduceMotion) {
            flashAlpha = 0.55f
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(180)
            flashAlpha = 0f
        }

        // Play 6-8s scripted fight from rounds
        stage = BattleStage.ARENA_FIGHT
        val rounds = sim.rounds
        for ((idx, r) in rounds.withIndex()) {
            if (stage != BattleStage.ARENA_FIGHT) return@LaunchedEffect
            activeRoundIdx = idx
            activeAttackLabel = r.attackName

            val isA = r.attackerSlot == "A"
            if (!reduceMotion) {
                // Wind-up + lunge (~340ms)
                val target = if (isA) lungeA else lungeB
                target.animateTo(if (isA) -14f else 14f, tween(130, easing = FastOutSlowInEasing))
                target.animateTo(if (isA) 44f else -44f, tween(210, easing = FastOutSlowInEasing))
                // 80ms impact freeze + shake
                flashAlpha = 0.28f
                shakeX.snapTo(10f)
                shakeX.animateTo(-10f, tween(40))
                shakeX.animateTo(0f, tween(40))
                delay(80)
                flashAlpha = 0f
                target.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
            } else {
                delay(420)
            }

            hpA = r.hpAfterA
            hpB = r.hpAfterB
            delay(720)
        }

        if (stage == BattleStage.ARENA_FIGHT) {
            koState = sim.winnerSlot
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(1100)
            stage = BattleStage.REPORT
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header: "Battle" + Swap + Mute + Skip
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (p.dark) Color(0xFF1A1A20) else p.flatFill)
                    .mochyPress {
                        stage = BattleStage.REPORT
                        onBack()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = p.text, modifier = Modifier.size(19.dp))
            }
            Text("Battle", color = p.text, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))

            IconButton(
                onClick = {
                    swapIds = swapIds.second to swapIds.first
                    runKey++
                }
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = "Swap Fighters", tint = p.text)
            }
            if (stage == BattleStage.ARENA_FIGHT) {
                TextButton(onClick = { stage = BattleStage.REPORT }) {
                    Icon(Icons.Default.SkipNext, contentDescription = null, tint = p.accentA, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Skip", color = p.accentA, fontWeight = FontWeight.Bold)
                }
            }
        }

        AnimatedContent(
            targetState = stage,
            transitionSpec = { fadeIn(tween(340)) togetherWith fadeOut(tween(240)) },
            label = "battleStage"
        ) { st ->
            when (st) {
                BattleStage.ERROR -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(errorMsg ?: "Something went wrong.", color = p.textMuted, textAlign = TextAlign.Center)
                            Button(
                                onClick = { runKey++ },
                                colors = ButtonDefaults.buttonColors(containerColor = p.accentA, contentColor = onAccent),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                BattleStage.ARENA_LOADING, BattleStage.ARENA_FIGHT -> {
                    BattleArenaView(
                        a = dossierA,
                        b = dossierB,
                        quickA = quickA,
                        quickB = quickB,
                        backdropA = backdropA,
                        backdropB = backdropB,
                        isLoading = st == BattleStage.ARENA_LOADING,
                        hpA = hpA,
                        hpB = hpB,
                        lungeA = lungeA.value,
                        lungeB = lungeB.value,
                        shakeX = shakeX.value,
                        flashAlpha = flashAlpha,
                        attackLabel = activeAttackLabel,
                        koState = koState,
                        reduceMotion = reduceMotion,
                        animate = isScreenVisible,
                        accentA = p.accentA,
                        accentB = accentB,
                        onAccent = onAccent,
                        p = p
                    )
                }

                BattleStage.REPORT -> {
                    val a = dossierA
                    val b = dossierB
                    val sim = simResult
                    if (a == null || b == null || sim == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No report available.", color = p.textMuted)
                        }
                    } else {
                        BattleReportView(
                            a = a,
                            b = b,
                            sim = sim,
                            reportTab = reportTab,
                            onSelectTab = { reportTab = it },
                            enriching = enriching,
                            onRunEnrich = {
                                if (!enriching) {
                                    enriching = true
                                    scope.launch {
                                        val tok = SupabaseRepository().getValidAuthToken() ?: token
                                        token = tok
                                        if (tok.isBlank()) {
                                            android.widget.Toast.makeText(ctx, "Sign in to run AI Enrich", android.widget.Toast.LENGTH_SHORT).show()
                                        } else {
                                            val newA = if (!a.aiEnriched) CharacterIntelligenceRepository.enrichWithZenkaAi(tok, a) else a
                                            val newB = if (!b.aiEnriched) CharacterIntelligenceRepository.enrichWithZenkaAi(tok, b) else b
                                            dossierA = newA
                                            dossierB = newB
                                            val nextSim = CharacterIntelligenceRepository.simulateBattle(tok, newA, newB)
                                            simResult = nextSim
                                            if (!nextSim.hasStats) {
                                                android.widget.Toast.makeText(ctx, "AI Enrich could not get stats right now. Please retry.", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        enriching = false
                                    }
                                }
                            },
                            onRematch = { runKey++ },
                            onNewFighters = { onBack() },
                            onShare = {
                                val prob = sim.winProbabilityA?.let { "$it% vs ${100 - it}%" } ?: "Pending"
                                val txt = "${a.name} vs ${b.name} — ${sim.winnerName} ($prob)\n${sim.summary}"
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, txt)
                                }
                                ctx.startActivity(Intent.createChooser(send, "Share Battle Result"))
                            },
                            onOpenCharacter = onOpenCharacter,
                            accentA = p.accentA,
                            accentB = accentB,
                            onAccent = onAccent,
                            reduceMotion = reduceMotion,
                            p = p
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BattleArenaView(
    a: CharacterDossier?,
    b: CharacterDossier?,
    quickA: CharacterSummary? = null,
    quickB: CharacterSummary? = null,
    backdropA: String?,
    backdropB: String?,
    isLoading: Boolean,
    hpA: Int,
    hpB: Int,
    lungeA: Float,
    lungeB: Float,
    shakeX: Float,
    flashAlpha: Float,
    attackLabel: String,
    koState: String?,
    reduceMotion: Boolean,
    animate: Boolean,
    accentA: Color,
    accentB: Color,
    onAccent: Color,
    p: com.nyyrox.aniverse.ui.screens.HomePalette
) {
    val inf = rememberInfiniteTransition(label = "arenaFloat")
    val idleFloat by if (animate && !reduceMotion) {
        inf.animateFloat(
            initialValue = -5f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "floatY"
        )
    } else remember { mutableFloatStateOf(0f) }

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(a?.id, b?.id) { entered = true }
    val slideA by animateFloatAsState(if (entered || reduceMotion) 0f else -140f, tween(420, easing = FastOutSlowInEasing), label = "slideA")
    val slideB by animateFloatAsState(if (entered || reduceMotion) 0f else 140f, tween(420, easing = FastOutSlowInEasing), label = "slideB")

    val animHpA by animateFloatAsState(hpA / 100f, tween(420, easing = FastOutSlowInEasing), label = "hpA")
    val animHpB by animateFloatAsState(hpB / 100f, tween(420, easing = FastOutSlowInEasing), label = "hpB")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { translationX = if (reduceMotion) 0f else shakeX }
    ) {
        // Split TMDB Show Backdrops
        Row(Modifier.fillMaxSize().alpha(0.32f)) {
            AsyncImage(
                model = backdropA ?: a?.bannerUrl ?: a?.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            AsyncImage(
                model = backdropB ?: b?.bannerUrl ?: b?.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(p.bg.copy(alpha = 0.78f), p.bg.copy(alpha = 0.45f), p.bg.copy(alpha = 0.92f)))
            )
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // HP Bars Row
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(a?.name ?: quickA?.name ?: "Fighter A", color = p.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(animHpA.coerceIn(0f, 1f)).background(accentA))
                    }
                    Text("$hpA HP", color = p.textMuted, fontSize = 10.5.sp)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(b?.name ?: quickB?.name ?: "Fighter B", color = p.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))) {
                        Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(animHpB.coerceIn(0f, 1f)).background(accentB))
                    }
                    Text("$hpB HP", color = p.textMuted, fontSize = 10.5.sp)
                }
            }

            // Center VS Fighters
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val winScaleA by animateFloatAsState(if (koState == "A") 1.12f else if (koState == "B") 0.90f else 1f, tween(380), label = "wA")
                    val winScaleB by animateFloatAsState(if (koState == "B") 1.12f else if (koState == "A") 0.90f else 1f, tween(380), label = "wB")
                    val greyMatrix = remember { ColorMatrix().apply { setToSaturation(0f) } }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                translationX = slideA + lungeA
                                translationY = idleFloat
                                scaleX = winScaleA
                                scaleY = winScaleA
                            }
                    ) {
                        AsyncImage(
                            model = a?.imageUrl ?: quickA?.imageUrl,
                            contentDescription = a?.name ?: quickA?.name,
                            contentScale = ContentScale.Crop,
                            colorFilter = if (koState == "B") ColorFilter.colorMatrix(greyMatrix) else null,
                            modifier = Modifier
                                .size(126.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .border(2.5.dp, if (koState == "A") Color(0xFFFBBF24) else accentA, RoundedCornerShape(24.dp))
                        )
                    }

                    Text(
                        text = if (koState == "DRAW") "DRAW" else if (koState != null) "K.O." else "VS",
                        color = if (koState != null) Color(0xFFFBBF24) else accentA,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                translationX = slideB + lungeB
                                translationY = -idleFloat
                                scaleX = winScaleB
                                scaleY = winScaleB
                            }
                    ) {
                        AsyncImage(
                            model = b?.imageUrl ?: quickB?.imageUrl,
                            contentDescription = b?.name ?: quickB?.name,
                            contentScale = ContentScale.Crop,
                            colorFilter = if (koState == "A") ColorFilter.colorMatrix(greyMatrix) else null,
                            modifier = Modifier
                                .size(126.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .border(2.5.dp, if (koState == "B") Color(0xFFFBBF24) else accentB, RoundedCornerShape(24.dp))
                        )
                    }
                }

                // Floating attack name
                androidx.compose.animation.AnimatedVisibility(
                    visible = attackLabel.isNotBlank() && koState == null,
                    enter = fadeIn(tween(150)),
                    exit = fadeOut(tween(150)),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentA,
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = attackLabel,
                            color = onAccent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Bottom arena status
            Text(
                text = when {
                    koState == "DRAW" -> "Too close to call — Draw!"
                    koState == "A" -> "${a?.name} takes the win!"
                    koState == "B" -> "${b?.name} takes the win!"
                    isLoading -> "Analyzing combat stats & ability counters..."
                    else -> "Simulating clash..."
                },
                color = p.textMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            )
        }

        if (flashAlpha > 0f && !reduceMotion) {
            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flashAlpha)))
        }
    }
}

@Composable
private fun BattleReportView(
    a: CharacterDossier,
    b: CharacterDossier,
    sim: BattleSimulationResult,
    reportTab: Int,
    onSelectTab: (Int) -> Unit,
    enriching: Boolean,
    onRunEnrich: () -> Unit,
    onRematch: () -> Unit,
    onNewFighters: () -> Unit,
    onShare: () -> Unit,
    onOpenCharacter: (Int) -> Unit,
    accentA: Color,
    accentB: Color,
    onAccent: Color,
    reduceMotion: Boolean,
    p: com.nyyrox.aniverse.ui.screens.HomePalette
) {
    val cardBg = if (p.dark) Color(0xFF16161C) else p.flatFill
    val tabs = listOf("Verdict", "Stats", "Abilities", "Fight")
    val animProb by animateIntAsState(
        targetValue = sim.winProbabilityA ?: 50,
        animationSpec = tween(if (reduceMotion) 0 else 750, easing = FastOutSlowInEasing),
        label = "winPct"
    )

    Column(Modifier.fillMaxSize()) {
        // Tabs Row
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                val sel = reportTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(CircleShape)
                        .background(if (sel) accentA else cardBg)
                        .mochyPress { onSelectTab(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (sel) onAccent else p.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // VS Header Card
            item("vs_hdr") {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cardBg).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FighterCard(a, accentA, p, Modifier.weight(1f)) { onOpenCharacter(a.id) }
                    Text("VS", color = accentA, fontSize = 18.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp))
                    FighterCard(b, accentB, p, Modifier.weight(1f)) { onOpenCharacter(b.id) }
                }
            }

            when (reportTab) {
                0 -> { // Verdict
                    item("verdict_card") {
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cardBg).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!sim.hasStats) {
                                Text("No verified combat stats yet", color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(sim.summary, color = p.textMuted, fontSize = 13.sp, lineHeight = 19.sp)
                                Button(
                                    onClick = onRunEnrich,
                                    enabled = !enriching,
                                    colors = ButtonDefaults.buttonColors(containerColor = accentA, contentColor = onAccent),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (enriching) "Running AI Enrich..." else "Run AI Enrich", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (sim.isTooCloseToCall) "Too close to call" else sim.winnerName,
                                        color = accentA,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Surface(shape = CircleShape, color = accentA.copy(alpha = 0.16f)) {
                                        Text(sim.difficulty, color = accentA, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                    }
                                }
                                Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(accentB)) {
                                    Box(Modifier.fillMaxHeight().fillMaxWidth(animProb / 100f).background(accentA))
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${a.name}: $animProb%", color = accentA, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text("${b.name}: ${100 - animProb}%", color = accentB, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(sim.summary, color = p.text, fontSize = 13.sp, lineHeight = 19.sp)
                                if (sim.keyFactors.isNotEmpty()) {
                                    Text("3 Deciding Factors", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    sim.keyFactors.take(3).forEach { f ->
                                        Text("• $f", color = p.textMuted, fontSize = 12.5.sp, lineHeight = 18.sp)
                                    }
                                }
                                if (sim.howLoserCouldWin.isNotBlank()) {
                                    Text("How the loser could win", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(sim.howLoserCouldWin, color = p.textMuted, fontSize = 12.5.sp, lineHeight = 18.sp)
                                }
                                if (sim.sources.isNotEmpty()) {
                                    val srcLabel = sim.sources.joinToString(" · ") + if (sim.hasEstimatedStats) " (includes estimated stats)" else ""
                                    Text("Sources: $srcLabel", color = p.textMuted.copy(alpha = 0.78f), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                1 -> { // Stats
                    item("stats_radar") {
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cardBg).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("6-Axis Power Radar", color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            if (!sim.hasStats) {
                                Button(
                                    onClick = onRunEnrich,
                                    enabled = !enriching,
                                    colors = ButtonDefaults.buttonColors(containerColor = accentA, contentColor = onAccent),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (enriching) "Running AI Enrich..." else "Run AI Enrich", fontWeight = FontWeight.Bold)
                                }
                            }
                            PowerRadarChartCanvas(
                                axes = a.powerStats.axes,
                                secondaryAxes = b.powerStats.axes,
                                accentA = accentA,
                                accentB = accentB,
                                gridColor = p.textMuted,
                                labelColor = p.text
                            )
                            val labels = listOf("str" to "Strength", "spd" to "Speed", "dur" to "Durability", "int" to "Intelligence", "nrg" to "Energy/Hax", "cmb" to "Combat Skill")
                            labels.forEachIndexed { idx, (k, label) ->
                                val axA = a.powerStats.axes.firstOrNull { it.key.equals(k, true) || it.label.contains(label, true) }
                                val axB = b.powerStats.axes.firstOrNull { it.key.equals(k, true) || it.label.contains(label, true) }
                                val vA = axA?.value ?: 0
                                val vB = axB?.value ?: 0
                                val est = (axA?.origin != InfoOriginTag.CANON) || (axB?.origin != InfoOriginTag.CANON)
                                val fillA by animateFloatAsState(vA / 100f, tween(if (reduceMotion) 0 else 450 + idx * 90), label = "sA$idx")
                                val fillB by animateFloatAsState(vB / 100f, tween(if (reduceMotion) 0 else 450 + idx * 90), label = "sB$idx")
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("$vA", color = accentA, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        Text(if (est) "$label (estimated)" else label, color = p.textMuted, fontSize = 11.5.sp)
                                        Text("$vB", color = accentB, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))) {
                                            Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(fillA).background(accentA))
                                        }
                                        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))) {
                                            Box(Modifier.fillMaxHeight().fillMaxWidth(fillB).background(accentB))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> { // Abilities & Counters
                    if (sim.counters.isNotEmpty()) {
                        item("counters") {
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cardBg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Ability Counters", color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                sim.counters.forEach { c -> Text("• $c", color = p.textMuted, fontSize = 12.5.sp) }
                            }
                        }
                    }
                    item("abilities_list") {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cardBg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${a.name} Abilities", color = accentA, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            if (a.abilities.isEmpty()) Text("No abilities analyzed yet.", color = p.textMuted, fontSize = 12.sp)
                            else a.abilities.take(5).forEach { ab -> Text("• ${ab.name} (${ab.category}): ${ab.description}", color = p.textMuted, fontSize = 12.sp) }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            Text("${b.name} Abilities", color = accentB, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            if (b.abilities.isEmpty()) Text("No abilities analyzed yet.", color = p.textMuted, fontSize = 12.sp)
                            else b.abilities.take(5).forEach { ab -> Text("• ${ab.name} (${ab.category}): ${ab.description}", color = p.textMuted, fontSize = 12.sp) }
                        }
                    }
                }

                3 -> { // Fight Rounds
                    items(sim.rounds, key = { "r_${it.roundNumber}_${it.attackName}" }) { r ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(cardBg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Round ${r.roundNumber} · ${if (r.attackerSlot == "A") a.name else b.name}", color = if (r.attackerSlot == "A") accentA else accentB, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                Text("HP ${r.hpAfterA} / ${r.hpAfterB}", color = p.textMuted, fontSize = 11.5.sp)
                            }
                            Text(r.attackName, color = p.text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            if (r.note.isNotBlank()) Text(r.note, color = p.textMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Bottom Action Row: Rematch, New fighters, Share
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onRematch,
                colors = ButtonDefaults.buttonColors(containerColor = accentA, contentColor = onAccent),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Rematch", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onNewFighters,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, p.textMuted.copy(alpha = 0.35f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text("New fighters", color = p.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onShare,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, p.textMuted.copy(alpha = 0.35f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = "Share", tint = p.text, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun FighterCard(
    d: CharacterDossier,
    ringColor: Color,
    p: com.nyyrox.aniverse.ui.screens.HomePalette,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier.mochyPress { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AsyncImage(
            model = d.imageUrl,
            contentDescription = d.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(68.dp).clip(CircleShape)
        )
        Spacer(Modifier.height(6.dp))
        Text(d.name, color = ringColor, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Text(d.appearances.firstOrNull()?.title ?: "", color = p.textMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}
