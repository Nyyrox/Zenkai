package com.nyyrox.aniverse.ui2.settings

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.SettingsRow
import com.nyyrox.aniverse.ui2.components.SettingsSwitch
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.motion.HapticStrength
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

@Composable
fun SettingsAppearanceScreen(
    state: AppearanceState,
    onSelectHaptics: (HapticStrength) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    hasMiniPlayer: Boolean = false,
    modifier: Modifier = Modifier,
) {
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
