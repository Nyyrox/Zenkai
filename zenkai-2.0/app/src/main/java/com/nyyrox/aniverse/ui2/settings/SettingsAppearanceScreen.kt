package com.nyyrox.aniverse.ui2.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.SettingsRow
import com.nyyrox.aniverse.ui2.components.SettingsSwitch
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.motion.HapticStrength
import com.nyyrox.aniverse.ui2.motion.ZenkaiMotion
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

private val AppLanguageOptions = listOf(
    "" to "System default",
    "en" to "English",
    "hi" to "Hindi (हिन्दी)",
    "bn" to "Bengali (বাংলা)",
    "ta" to "Tamil (தமிழ்)",
    "te" to "Telugu (తెలుగు)",
    "ja" to "Japanese (日本語)",
    "ko" to "Korean (한국어)",
    "es" to "Spanish (Español)",
    "fr" to "French (Français)",
    "de" to "German (Deutsch)",
    "pt" to "Portuguese (Português)",
    "it" to "Italian (Italiano)",
    "ru" to "Russian (Русский)",
    "ar" to "Arabic (العربية)",
    "id" to "Indonesian (Bahasa)",
    "tr" to "Turkish (Türkçe)",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAppearanceScreen(
    state: AppearanceState,
    onSelectHaptics: (HapticStrength) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    onSelectAnimationSpeed: (Float) -> Unit = {},
    onSelectAppLanguage: (String) -> Unit = {},
    onToggleNsfw: (Boolean) -> Unit = {},
    hasMiniPlayer: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var showLanguageSheet by remember { mutableStateOf(false) }
    val currentLanguageLabel = remember(state.appLanguageTag) {
        AppLanguageOptions.firstOrNull { it.first == state.appLanguageTag }?.second ?: "System default"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 16.dp,
        ),
    ) {
        item(key = "haptics_label") {
            SettingsGroupLabel("Haptics")
        }
        item(key = "haptics_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    HapticStrength.OFF to "Off",
                    HapticStrength.GENTLE to "Gentle",
                    HapticStrength.MEDIUM to "Strong",
                ).forEach { (strength, label) ->
                    ZenkaiChip(
                        label = label,
                        selected = state.hapticStrength == strength,
                        onClick = { onSelectHaptics(strength) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        item(key = "motion_label") {
            SettingsGroupLabel("Motion")
        }
        item(key = "reduce_motion") {
            SettingsSwitch(
                title = "Reduce motion",
                subtitle = "Replace spring physics with 120ms fades",
                checked = state.reduceMotion,
                onCheckedChange = onToggleReduceMotion,
                icon = Icons.Outlined.Animation,
            )
        }
        item(key = "anim_speed_row") {
            SettingsRow(
                title = "Animation speed",
                subtitle = "${state.animationSpeed}x (AppMotion stops)",
                icon = Icons.Outlined.Speed,
                showChevron = false,
                onClick = {},
            )
        }
        item(key = "anim_speed_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ZenkaiMotion.AnimationSpeeds.forEach { stop ->
                    val label = if (stop == 1f) "1x" else "${stop}x"
                    ZenkaiChip(
                        label = label,
                        selected = kotlin.math.abs(state.animationSpeed - stop) < 0.01f,
                        onClick = { onSelectAnimationSpeed(stop) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        item(key = "locale_label") {
            SettingsGroupLabel("Language")
        }
        item(key = "app_language") {
            SettingsRow(
                title = "App language",
                subtitle = currentLanguageLabel,
                icon = Icons.Outlined.Language,
                onClick = { showLanguageSheet = true },
            )
            Spacer(Modifier.height(12.dp))
        }

        item(key = "theme_label") {
            SettingsGroupLabel("Theme")
        }
        item(key = "monochrome_info") {
            SettingsRow(
                title = "Pure monochrome",
                subtitle = "Pure black #000000 with white-alpha ladder",
                icon = Icons.Outlined.Contrast,
                showChevron = false,
                onClick = {},
            )
        }
    }

    if (showLanguageSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLanguageSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ZenkaiTokens.ChromeGlassColor,
            contentColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp),
            ) {
                Text(
                    text = "App language",
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                )
                Spacer(Modifier.height(10.dp))
                AppLanguageOptions.forEach { (tag, label) ->
                    SettingsRow(
                        title = label,
                        subtitle = if (state.appLanguageTag == tag) "Selected" else null,
                        showChevron = false,
                        onClick = {
                            onSelectAppLanguage(tag)
                            showLanguageSheet = false
                        },
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SettingsAppearanceScreenPreview() {
    ZenkaiTheme {
        Column(Modifier.background(ZenkaiTokens.Background)) {
            SettingsAppearanceScreen(
                state = AppearanceState(),
                onSelectHaptics = {},
                onToggleReduceMotion = {},
            )
        }
    }
}
