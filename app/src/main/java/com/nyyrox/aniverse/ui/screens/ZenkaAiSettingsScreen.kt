package com.nyyrox.aniverse.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.ai.UserAiSettings
import com.nyyrox.aniverse.data.ai.ZenkaAiRepository
import com.nyyrox.aniverse.data.community.HubRepository
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZenkaAiSettingsScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalAppColors.current
    val scope = rememberCoroutineScope()
    val userId = (vm.authState as? AuthState.LoggedIn)?.userId ?: vm.supabaseRepo.getCurrentUserId().orEmpty()

    var settings by remember { mutableStateOf(ZenkaAiRepository.getCachedSettings(context)) }
    var isSaving by remember { mutableStateOf(false) }
    var isUploadingAvatar by remember { mutableStateOf(false) }
    var isUploadingBanner by remember { mutableStateOf(false) }

    LaunchedEffect(userId) {
        val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken().orEmpty()
        if (token.isNotBlank() && userId.isNotBlank()) {
            ZenkaAiRepository.fetchAiSettings(context, token, userId).onSuccess { loaded ->
                settings = loaded
            }
        }
    }

    fun uploadImage(uri: Uri, isBanner: Boolean) {
        scope.launch {
            val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken().orEmpty()
            if (token.isBlank()) {
                Toast.makeText(context, "Sign in to upload AI images", Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (isBanner) isUploadingBanner = true else isUploadingAvatar = true
            val res = HubRepository.uploadMedia(context, uri, token)
            if (isBanner) isUploadingBanner = false else isUploadingAvatar = false
            res.onSuccess { url ->
                settings = if (isBanner) settings.copy(bannerUrl = url) else settings.copy(avatarUrl = url)
                Toast.makeText(context, if (isBanner) "Banner uploaded" else "Avatar uploaded", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Upload failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadImage(uri, isBanner = false)
    }
    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadImage(uri, isBanner = true)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Text("AI Companion Settings", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = {
                    if (isSaving) return@Button
                    isSaving = true
                    scope.launch {
                        val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken().orEmpty()
                        val res = ZenkaAiRepository.saveAiSettings(context, token, userId, settings)
                        isSaving = false
                        res.onSuccess {
                            settings = it
                            Toast.makeText(context, "AI companion saved", Toast.LENGTH_SHORT).show()
                            onBack()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Saved locally", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                enabled = !isSaving && !isUploadingAvatar && !isUploadingBanner,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(if (isSaving) "..." else "Save", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        HorizontalDivider(color = colors.glass.border)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Live Companion Card Preview (Banner + Avatar)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.glass.border, RoundedCornerShape(18.dp))
            ) {
                if (!settings.bannerUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = settings.bannerUrl,
                        contentDescription = "AI Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF141418))
                            .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!settings.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = settings.avatarUrl,
                                contentDescription = "AI Avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                    }
                    Column {
                        Text(
                            text = settings.aiName.ifBlank { "Haru" },
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${settings.gender.replaceFirstChar { it.uppercase() }} · ${presetLabel(settings.personalityPreset)}",
                            color = Color(0xFFD4D4D8),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Image Upload Buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { avatarPicker.launch("image/*") },
                    enabled = !isUploadingAvatar,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary)
                ) {
                    if (isUploadingAvatar) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(15.dp), color = colors.accent)
                    } else {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isUploadingAvatar) "Uploading..." else "Upload Avatar", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { bannerPicker.launch("image/*") },
                    enabled = !isUploadingBanner,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary)
                ) {
                    if (isUploadingBanner) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(15.dp), color = colors.accent)
                    } else {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isUploadingBanner) "Uploading..." else "Upload Banner", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Companion Name
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Companion Name", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = settings.aiName,
                    onValueChange = { settings = settings.copy(aiName = it.take(40)) },
                    placeholder = { Text("Haru", color = colors.textMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.glass.border
                    )
                )
            }

            // Gender
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Gender", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("male" to "Male", "female" to "Female", "neutral" to "Neutral").forEach { (key, label) ->
                        val sel = settings.gender == key
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (sel) colors.accent else colors.surfaceElevated)
                                .border(1.dp, if (sel) colors.accent else colors.glass.border, CircleShape)
                                .clickable { settings = settings.copy(gender = key) }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (sel) colors.onAccent else colors.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Personality Preset
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Personality Style", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "calm_companion" to "Calm Companion",
                        "sweet_caring" to "Sweet & Caring",
                        "playful_tease" to "Playful Tease",
                        "tsundere" to "Tsundere",
                        "wise_mentor" to "Wise Mentor"
                    ).forEach { (key, label) ->
                        val sel = settings.personalityPreset == key
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (sel) colors.accent else colors.surfaceElevated)
                                .border(1.dp, if (sel) colors.accent else colors.glass.border, CircleShape)
                                .clickable { settings = settings.copy(personalityPreset = key) }
                                .padding(horizontal = 13.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (sel) colors.onAccent else colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Quick Character Templates
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Companion Character", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "haru" to "Haru (Calm Buddy)",
                        "mira" to "Mira (Witty & Independent)",
                        "custom" to "+ Custom Friend"
                    ).forEach { (key, label) ->
                        val sel = (key == "haru" && settings.aiName == "Haru") || (key == "mira" && settings.aiName == "Mira")
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (sel) colors.accent else colors.surfaceElevated)
                                .border(1.dp, if (sel) colors.accent else colors.glass.border, CircleShape)
                                .clickable {
                                    settings = when (key) {
                                        "haru" -> UserAiSettings(avatarUrl = settings.avatarUrl, bannerUrl = settings.bannerUrl)
                                        "mira" -> settings.copy(
                                            aiName = "Mira",
                                            gender = "female",
                                            personalityPreset = "playful_tease",
                                            purpose = "Anime, tech, games & midnight talks",
                                            replyStyle = "witty_banter",
                                            charm = 75,
                                            attraction = 35,
                                            affection = 70,
                                            humor = 80,
                                            sarcasm = 65,
                                            independence = 85,
                                            emotionalIntelligence = 85,
                                            initiative = 75,
                                            roleplayIntensity = 45,
                                            customPrompt = "A witty, emotionally intelligent anime-loving companion. Playfully teases the user, remembers meaningful conversations, has her own opinions instead of blindly agreeing, and knows when to be serious."
                                        )
                                        else -> settings.copy(aiName = "", purpose = "", customPrompt = "")
                                    }
                                }
                                .padding(horizontal = 13.dp, vertical = 8.dp)
                        ) {
                            Text(label, color = if (sel) colors.onAccent else colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Emotional Sliders: Humor, Sarcasm, Independence, EQ, Initiative, Roleplay, Charm, Attraction, Affection
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("What do you want them for?", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = settings.purpose,
                    onValueChange = { settings = settings.copy(purpose = it.take(120)) },
                    placeholder = { Text("e.g. Anime & midnight talks, Study buddy, Roast partner", color = colors.textMuted, fontSize = 12.5.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.glass.border,
                        focusedContainerColor = colors.surfaceElevated,
                        unfocusedContainerColor = colors.surfaceElevated
                    )
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How should they reply?", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "casual_natural" to "Casual & Natural",
                        "witty_banter" to "Witty & Teasing",
                        "warm_caring" to "Warm & Caring",
                        "immersive_rp" to "Immersive RP",
                        "direct_real" to "Direct & Real"
                    ).forEach { (key, label) ->
                        val sel = settings.replyStyle == key
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (sel) colors.accent else colors.surfaceElevated)
                                .border(1.dp, if (sel) colors.accent else colors.glass.border, CircleShape)
                                .clickable { settings = settings.copy(replyStyle = key) }
                                .padding(horizontal = 13.dp, vertical = 8.dp)
                        ) {
                            Text(label, color = if (sel) colors.onAccent else colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            ToneSlider(label = "Humor", value = settings.humor, onValueChange = { settings = settings.copy(humor = it) })
            ToneSlider(label = "Sarcasm", value = settings.sarcasm, onValueChange = { settings = settings.copy(sarcasm = it) })
            ToneSlider(label = "Independence (Own Opinions)", value = settings.independence, onValueChange = { settings = settings.copy(independence = it) })
            ToneSlider(label = "Emotional Intelligence", value = settings.emotionalIntelligence, onValueChange = { settings = settings.copy(emotionalIntelligence = it) })
            ToneSlider(label = "Initiative", value = settings.initiative, onValueChange = { settings = settings.copy(initiative = it) })
            ToneSlider(label = "Roleplay Intensity", value = settings.roleplayIntensity, onValueChange = { settings = settings.copy(roleplayIntensity = it) })
            ToneSlider(
                label = "Charm",
                value = settings.charm,
                onValueChange = { settings = settings.copy(charm = it) }
            )
            ToneSlider(
                label = "Attraction",
                value = settings.attraction,
                onValueChange = { settings = settings.copy(attraction = it) }
            )
            ToneSlider(
                label = "Affection",
                value = settings.affection,
                onValueChange = { settings = settings.copy(affection = it) }
            )

            // Custom Backstory / Prompt
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Custom Backstory / Behavior (Optional)", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = settings.customPrompt,
                    onValueChange = { settings = settings.copy(customPrompt = it.take(500)) },
                    placeholder = { Text("e.g. Childhood friend who loves late-night anime marathons...", color = colors.textMuted, fontSize = 12.5.sp) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.glass.border
                    )
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ToneSlider(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit
) {
    val colors = LocalAppColors.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("$value%", color = colors.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(0, 100)) },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = colors.glass.border
            )
        )
    }
}

private fun presetLabel(key: String): String = when (key) {
    "sweet_caring" -> "Sweet & Caring"
    "playful_tease" -> "Playful Tease"
    "tsundere" -> "Tsundere"
    "wise_mentor" -> "Wise Mentor"
    else -> "Calm Companion"
}
