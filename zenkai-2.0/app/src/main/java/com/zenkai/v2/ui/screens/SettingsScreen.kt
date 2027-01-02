package com.zenkai.v2.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkai.v2.BuildConfig
import com.zenkai.v2.R
import com.zenkai.v2.ZenkaiCrashHandler
import com.zenkai.v2.data.AppPreferences
import com.zenkai.v2.data.ThemeMode
import com.zenkai.v2.data.ZenkaiUpdateInfo
import com.zenkai.v2.data.ZenkaiUpdater
import com.zenkai.v2.ui.theme.ZenkaiIcons
import kotlinx.coroutines.launch

private const val DISCORD_URL = "https://discord.gg/VXPfuDn3Qk"
private const val TELEGRAM_URL = "https://t.me/StreamverseOfc"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    languageCode: String,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (String) -> Unit,
    onImportAniList: suspend (String) -> Int = { 0 },
    onImportJson: (String) -> Int = { 0 },
    onExportJson: () -> String = { "[]" },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var crashLog by remember { mutableStateOf(ZenkaiCrashHandler.readLastCrash(context)) }
    var showCrashDialog by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<ZenkaiUpdateInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var downloadPct by remember { mutableStateOf<Int?>(null) }
    var downloadErr by remember { mutableStateOf<String?>(null) }
    var showThemeDropdown by remember { mutableStateOf(false) }
    var showLangSubmenu by remember { mutableStateOf(false) }
    var showDmcaSubmenu by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importUsername by remember { mutableStateOf("") }
    var importJsonText by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }

    val currentThemeLabel = when (themeMode) {
        ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
        ThemeMode.DARK -> stringResource(R.string.theme_dark)
        ThemeMode.LIGHT -> stringResource(R.string.theme_light)
    }
    val currentLangLabel = AppPreferences.supportedLanguages
        .firstOrNull { it.code == languageCode }?.nativeName ?: "English"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "title") {
            Text(
                text = stringResource(R.string.nav_settings),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Appearance Card (Theme Dropdown + Expandable Language Submenu)
        item(key = "appearance_card") {
            SettingsGroupCard(title = stringResource(R.string.settings_appearance)) {
                Box {
                    SettingsRowItem(
                        title = stringResource(R.string.settings_theme),
                        subtitle = currentThemeLabel,
                        trailing = "$currentThemeLabel ▾",
                        onClick = { showThemeDropdown = true }
                    )
                    DropdownMenu(
                        expanded = showThemeDropdown,
                        onDismissRequest = { showThemeDropdown = false }
                    ) {
                        listOf(
                            ThemeMode.SYSTEM to R.string.theme_system,
                            ThemeMode.DARK to R.string.theme_dark,
                            ThemeMode.LIGHT to R.string.theme_light
                        ).forEach { (mode, res) ->
                            DropdownMenuItem(
                                text = { Text(stringResource(res)) },
                                onClick = {
                                    showThemeDropdown = false
                                    onThemeChange(mode)
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                SettingsRowItem(
                    title = stringResource(R.string.settings_language),
                    subtitle = currentLangLabel,
                    trailing = if (showLangSubmenu) "Hide ▴" else "Change ▾",
                    onClick = { showLangSubmenu = !showLangSubmenu }
                )

                AnimatedVisibility(visible = showLangSubmenu) {
                    FlowRow(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppPreferences.supportedLanguages.forEach { lang ->
                            val selected = lang.code == languageCode
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable {
                                        showLangSubmenu = false
                                        onLanguageChange(lang.code)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = lang.nativeName,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = lang.englishName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Watchlist & Library Card
        item(key = "watchlist_card") {
            SettingsGroupCard(title = "Watchlist & Library") {
                SettingsRowItem(
                    title = "Import Watchlist",
                    subtitle = "Import from AniList username or JSON backup",
                    trailing = "Import ›",
                    onClick = { showImportDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                SettingsRowItem(
                    title = "Export Watchlist",
                    subtitle = "Copy your current library as JSON",
                    trailing = "Copy",
                    onClick = {
                        val exported = onExportJson()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Zenkai Watchlist", exported))
                        Toast.makeText(context, "Watchlist copied to clipboard", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        // Community Card (Discord & Telegram)
        item(key = "community_card") {
            SettingsGroupCard(title = "Community") {
                SettingsRowItem(
                    title = "Discord",
                    subtitle = "Join the Zenkai community server",
                    trailing = "Open ›",
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DISCORD_URL)))
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                SettingsRowItem(
                    title = "Telegram",
                    subtitle = "Updates, releases, and announcements",
                    trailing = "Open ›",
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TELEGRAM_URL)))
                        }
                    }
                )
            }
        }

        // Legal & Diagnostics Card (DMCA Submenu + Crash Log + About)
        item(key = "legal_diagnostics_card") {
            SettingsGroupCard(title = "Legal & Diagnostics") {
                SettingsRowItem(
                    title = "DMCA & Disclaimer",
                    subtitle = "Content indexing & copyright notice",
                    trailing = if (showDmcaSubmenu) "Hide ▴" else "Read ▾",
                    onClick = { showDmcaSubmenu = !showDmcaSubmenu }
                )
                AnimatedVisibility(visible = showDmcaSubmenu) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "DMCA Notice",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Zenkai does not host, upload, or store any video or media files on its own servers. All metadata is fetched from public APIs (TMDB & AniList) and streams are resolved directly from third-party providers. For copyright or takedown requests, please contact the respective third-party host directly or reach out via our Telegram/Discord channels.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                SettingsRowItem(
                    title = stringResource(R.string.settings_crash_log),
                    subtitle = if (crashLog != null) "Tap to inspect, copy, or clear"
                    else stringResource(R.string.settings_no_crash),
                    trailing = "View ›",
                    onClick = {
                        crashLog = ZenkaiCrashHandler.readLastCrash(context)
                        showCrashDialog = true
                    }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                SettingsRowItem(
                    title = "Updates & Changelog",
                    subtitle = if (checkingUpdate) "Checking zenkai-tv releases…" else "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    trailing = "Check ›",
                    onClick = {
                        if (!checkingUpdate) {
                            scope.launch {
                                checkingUpdate = true
                                updateInfo = ZenkaiUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
                                checkingUpdate = false
                                showUpdateDialog = true
                            }
                        }
                    }
                )
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { if (!isImporting) showImportDialog = false },
            title = { Text("Import Watchlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter an AniList username or paste an exported Zenkai JSON:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = importUsername,
                        onValueChange = { importUsername = it },
                        label = { Text("AniList Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = importJsonText,
                        onValueChange = { importJsonText = it },
                        label = { Text("Or Paste JSON") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isImporting,
                    onClick = {
                        scope.launch {
                            isImporting = true
                            val count = when {
                                importUsername.trim().isNotBlank() -> onImportAniList(importUsername.trim())
                                importJsonText.trim().isNotBlank() -> onImportJson(importJsonText.trim())
                                else -> 0
                            }
                            isImporting = false
                            showImportDialog = false
                            Toast.makeText(
                                context,
                                if (count > 0) "Imported $count items" else "Nothing imported",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    Text(if (isImporting) "Importing…" else "Import")
                }
            },
            dismissButton = {
                TextButton(enabled = !isImporting, onClick = { showImportDialog = false }) {
                    Text(stringResource(R.string.action_back))
                }
            }
        )
    }

    if (showUpdateDialog) {
        val info = updateInfo
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            title = {
                Text(
                    when {
                        info == null -> "Updates"
                        info.isNewer -> "Update Available: ${info.title}"
                        else -> "${info.title} (Latest)"
                    }
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (info == null) {
                        Text("Could not reach GitHub releases.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Tag: ${info.tag}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (downloadPct != null) {
                            Text("Downloading APK... ${downloadPct}%", style = MaterialTheme.typography.bodySmall)
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { (downloadPct ?: 0) / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (!downloadErr.isNullOrBlank()) {
                            Text("Download failed: $downloadErr", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        MarkdownReleaseNotes(
                            markdown = info.changelog.ifBlank { "No release notes provided." }
                        )
                    }
                }
            },
            confirmButton = {
                if (info != null && info.apkUrl.isNotBlank()) {
                    TextButton(
                        enabled = downloadPct == null,
                        onClick = {
                            if (info.apkUrl.contains(".apk", ignoreCase = true)) {
                                downloadErr = null
                                downloadPct = 0
                                scope.launch {
                                    val res = ZenkaiUpdater.downloadAndInstallApk(context, info.apkUrl) { pct ->
                                        downloadPct = pct
                                    }
                                    downloadPct = null
                                    if (res.isSuccess) {
                                        showUpdateDialog = false
                                    } else {
                                        downloadErr = res.exceptionOrNull()?.message ?: "Error"
                                    }
                                }
                            } else {
                                showUpdateDialog = false
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl))) }
                            }
                        }
                    ) {
                        Text(if (downloadPct != null) "Downloading..." else if (info.isNewer) "Install APK" else "Download APK")
                    }
                }
            },
            dismissButton = {
                if (downloadPct == null) {
                    TextButton(onClick = { showUpdateDialog = false; downloadErr = null }) {
                        Text(stringResource(R.string.action_back))
                    }
                }
            }
        )
    }

    if (showCrashDialog) {
        AlertDialog(
            onDismissRequest = { showCrashDialog = false },
            title = { Text(stringResource(R.string.settings_crash_log)) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(10.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = crashLog ?: stringResource(R.string.settings_no_crash),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                        )
                    }
                }
            },
            confirmButton = {
                if (crashLog != null) {
                    TextButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Zenkai Crash Log", crashLog))
                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                    }) { Text(stringResource(R.string.action_copy)) }
                }
            },
            dismissButton = {
                Row {
                    if (crashLog != null) {
                        TextButton(onClick = {
                            ZenkaiCrashHandler.clearLastCrash(context)
                            crashLog = null
                            showCrashDialog = false
                        }) { Text(stringResource(R.string.action_clear)) }
                    }
                    TextButton(onClick = { showCrashDialog = false }) {
                        Text(stringResource(R.string.action_back))
                    }
                }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(22.dp)),
            content = content
        )
    }
}

@Composable
private fun SettingsRowItem(
    title: String,
    subtitle: String,
    trailing: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing.isNotBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
