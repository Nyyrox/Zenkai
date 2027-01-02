package com.nyyrox.aniverse.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.supabase.CloudProfile
import com.nyyrox.aniverse.ui.components.decorations.AvatarDecorationRenderer
import com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.ui.theme.LocalIsDark
import com.nyyrox.aniverse.viewmodel.MainViewModel

// ============================================================================
// MESSAGES INBOX SCREEN
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesInboxScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit = {},
    showHeader: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val isDark = LocalIsDark.current
    val pageBg = colors.bg
    val cardSurface = colors.surfaceElevated
    val borderColor = colors.glass.border
    val textPrimary = colors.textPrimary
    val textSecondary = colors.textSecondary
    val textMuted = colors.textMuted
    val accent = colors.accent

    val partners = vm.recentDmPartners
    val isLoading = vm.isRecentDmsLoading

    LaunchedEffect(Unit) {
        vm.loadRecentDmPartners()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (!showHeader) Color(0xFF141416) else if (isDark) Color.Black else pageBg)
            .then(if (!showHeader) Modifier.padding(top = 12.dp) else Modifier)
    ) {
        // ── Top Bar ──
        if (showHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = textPrimary)
                }
                Text(
                    text = "Messages",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = textPrimary,
                    letterSpacing = 1.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // ── Search Bar ──
        var searchQuery by remember { mutableStateOf("") }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        "Search conversations...",
                        color = textMuted,
                        fontSize = 14.sp
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, null, tint = textMuted, modifier = Modifier.size(20.dp))
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = if (isDark) Color(0xFF0E0E12) else cardSurface,
                    unfocusedContainerColor = if (isDark) Color(0xFF0E0E12) else cardSurface,
                    cursorColor = accent,
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary
                ),
                shape = RoundedCornerShape(999.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(8.dp))

        // ── Content ──
        when {
            isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = accent, strokeWidth = 2.dp)
                }
            }

            partners.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Email,
                            null,
                            tint = textMuted,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "No conversations yet",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Visit a user's profile and send them a message",
                            fontSize = 13.sp,
                            color = textMuted
                        )
                    }
                }
            }

            else -> {
                val filteredPartners = if (searchQuery.isBlank()) partners
                else partners.filter { p ->
                    val name = p.displayName ?: p.username ?: ""
                    name.contains(searchQuery, ignoreCase = true)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 100.dp)
                ) {
                    items(filteredPartners, key = { it.id }) { partner ->
                        DmPartnerRow(
                            partner = partner,
                            accent = accent,
                            cardSurface = cardSurface,
                            borderColor = borderColor,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            textMuted = textMuted,
                            isDark = isDark,
                            onClick = {
                                vm.activeDmPartnerProfile = partner
                                vm.cacheProfile(partner)
                                onOpenChat(partner.id)
                            },
                            onLongClick = { onOpenUserProfile(partner.username ?: partner.id) }
                        )
                        androidx.compose.material3.HorizontalDivider(
                            color = if (isDark) Color(0x14FFFFFF) else borderColor.copy(alpha = 0.35f),
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(start = 76.dp, end = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DmPartnerRow(
    partner: CloudProfile,
    accent: Color,
    cardSurface: Color,
    borderColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    textMuted: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            val avatarUrl = partner.avatarUrl
            AvatarDecorationRenderer(
                decorationId = partner.avatarDecoration,
                frameId = partner.avatarFrame ?: partner.frame,
                size = 46.dp,
                modifier = Modifier.size(46.dp)
            ) {
                if (!avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = "Avatar",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, borderColor, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(accent.copy(alpha = 0.5f), accent.copy(alpha = 0.3f))
                                )
                            )
                            .border(1.5.dp, borderColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (partner.displayName ?: partner.username ?: "?")
                                .take(1).uppercase(),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            // Online indicator dot (decorative)
            if (partner.isAdmin == true || (partner.role != null && partner.role != "user")) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1a1a1a))
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF4ADE80))
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        // Name & username with custom font and text effect
        Column(modifier = Modifier.weight(1f)) {
            TextEffectRenderer(
                text = partner.displayName ?: partner.username ?: "Unknown",
                effectId = partner.equippedTextEffect ?: partner.textEffect,
                fontId = partner.equippedFontStyle,
                colorId = partner.nameColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!partner.username.isNullOrBlank()) {
                Text(
                    text = "@${partner.username}",
                    fontSize = 12.sp,
                    color = textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Chevron
        Icon(
            Icons.Default.ChevronRight,
            null,
            tint = textMuted.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp)
        )
    }

    // Divider
    HorizontalDivider(
        modifier = Modifier.padding(start = 76.dp, end = 16.dp),
        thickness = 0.5.dp,
        color = borderColor.copy(alpha = 0.5f)
    )
}
