package com.nyyrox.aniverse.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.cosmetics.CosmeticBundle
import com.nyyrox.aniverse.data.cosmetics.CosmeticCategory
import com.nyyrox.aniverse.data.cosmetics.CosmeticItem
import com.nyyrox.aniverse.data.cosmetics.CosmeticRepository
import com.nyyrox.aniverse.data.cosmetics.UserCustomization
import com.nyyrox.aniverse.data.economy.WalletRepository
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.ui.components.decorations.ThreadFrameContainer
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun CosmeticInventoryPanel(
    vm: MainViewModel,
    initialCategory: CosmeticCategory = CosmeticCategory.THREAD_FRAME,
    lockCategory: Boolean = false,
    onOpenWallet: (() -> Unit)? = null,
    onCustomizationUpdated: ((UserCustomization) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalAppColors.current
    val textPrimary = colors.textPrimary
    val textMuted = colors.textMuted

    val userId = (vm.authState as? AuthState.LoggedIn)?.userId ?: vm.supabaseRepo.getCurrentUserId().orEmpty()
    var bundle by remember { mutableStateOf(CosmeticRepository.getCachedBundle(context)) }
    var coinBalance by remember { mutableStateOf(WalletRepository.getCachedBalance(context)) }
    var isLoading by remember { mutableStateOf(bundle == null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var previewItemId by remember { mutableStateOf<String?>(null) }
    var busyItemId by remember { mutableStateOf<String?>(null) }
    var confirmPurchaseItem by remember { mutableStateOf<CosmeticItem?>(null) }
    var purchaseBusy by remember { mutableStateOf(false) }

    fun loadInventory() {
        scope.launch {
            if (bundle == null) isLoading = true
            errorMsg = null
            val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
            if (token.isNullOrBlank() || userId.isBlank()) {
                val catRes = CosmeticRepository.fetchPublicCatalog()
                isLoading = false
                catRes.onSuccess { items ->
                    bundle = CosmeticBundle(items = items)
                }.onFailure {
                    if (bundle == null) errorMsg = "Sign in to sync your cosmetic inventory."
                }
                return@launch
            }
            val res = CosmeticRepository.syncAndFetch(context, token, userId)
            WalletRepository.fetchWalletSummary(context, token, userId, limit = 1, offset = 0).onSuccess {
                coinBalance = it.balance
            }
            isLoading = false
            res.onSuccess {
                bundle = it
                onCustomizationUpdated?.invoke(it.customization)
            }.onFailure { err ->
                if (bundle == null) errorMsg = err.message ?: "Could not load cosmetics"
            }
        }
    }

    LaunchedEffect(userId) {
        loadInventory()
    }

    val currentBundle = bundle ?: CosmeticBundle()
    val themeCatalogOrder = remember {
        com.nyyrox.aniverse.data.repository.ThreadThemeCatalog.items
            .mapIndexed { idx, pair -> pair.first to idx }
            .toMap()
    }
    val categoryItems = remember(currentBundle.items, selectedCategory) {
        val filtered = currentBundle.items.filter { it.category == selectedCategory.key && it.isAvailable }
        if (selectedCategory == CosmeticCategory.THREAD_FRAME) {
            filtered.sortedWith(
                compareBy<CosmeticItem> { it.price }
                    .thenBy { themeCatalogOrder[it.id] ?: Int.MAX_VALUE }
                    .thenBy { rarityPriority(it.rarity) }
                    .thenBy { it.name }
            )
        } else {
            filtered.sortedWith(compareByDescending<CosmeticItem> { rarityPriority(it.rarity) }.thenBy { it.unlockRequirement })
        }
    }
    val equippedId = currentBundle.customization.equippedFor(selectedCategory.key)
    val activePreviewId = previewItemId ?: equippedId

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (lockCategory) selectedCategory.label else "Marketplace & Inventory",
                color = textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            ZenkaiCoinBadge(
                balance = coinBalance,
                onClick = onOpenWallet
            )
        }
        if (!lockCategory) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CosmeticCategory.entries) { cat ->
                    val sel = selectedCategory == cat
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (sel) colors.textPrimary else Color.Transparent)
                            .border(1.dp, if (sel) colors.textPrimary else colors.glass.border, CircleShape)
                            .clickable {
                                selectedCategory = cat
                                previewItemId = null
                            }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = cat.label,
                            color = if (sel) colors.bg else textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Live Preview for Thread Frames
        if (selectedCategory == CosmeticCategory.THREAD_FRAME) {
            ThreadFrameContainer(
                decorationId = activePreviewId,
                baseBackground = Color(0xFF0D0D11),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1B1B22)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (vm.userProfile.avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = vm.userProfile.avatarUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(34.dp).clip(CircleShape)
                                )
                            } else {
                                Text(
                                    text = vm.userProfile.displayName.take(1).ifBlank { "Z" }.uppercase(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                        Column {
                            Text(
                                text = vm.userProfile.displayName.ifBlank { vm.userProfile.username.ifBlank { "Zenkai Hunter" } },
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (activePreviewId != null) "Thread Frame Preview" else "Default Hub Card",
                                color = Color(0xFF9CA3AF),
                                fontSize = 11.sp
                            )
                        }
                    }
                    Text(
                        text = "This is how your Hub posts will look in the feed with the selected frame.",
                        color = Color(0xFFD4D4D8),
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = colors.accent, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
            }
        } else if (errorMsg != null && categoryItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF121216))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(errorMsg ?: "Error", color = textMuted, fontSize = 12.5.sp)
                OutlinedButton(
                    onClick = { loadInventory() },
                    border = BorderStroke(1.dp, colors.glass.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = textPrimary
                    ),
                    shape = CircleShape
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            // Option to clear / use Default
            if (equippedId != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF121216))
                        .clickable(enabled = busyItemId == null) {
                            busyItemId = "none"
                            scope.launch {
                                val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken().orEmpty()
                                val res = CosmeticRepository.equipCosmetic(context, token, userId, selectedCategory.key, null)
                                busyItemId = null
                                res.onSuccess { updated ->
                                    bundle = currentBundle.copy(customization = updated)
                                    previewItemId = null
                                    onCustomizationUpdated?.invoke(updated)
                                    Toast.makeText(context, "Unequipped", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Failed to unequip", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Reset to Default (None)", color = textMuted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("Unequip", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            categoryItems.forEach { item ->
                val owned = item.id in currentBundle.ownedIds
                val isEquipped = equippedId == item.id
                val isPreviewing = activePreviewId == item.id
                val isBusy = busyItemId == item.id

                val isThreadFrame = item.category == CosmeticCategory.THREAD_FRAME.key
                val itemContent: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = item.name,
                                    color = if (isThreadFrame) Color.White else textPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                AnimatedRarityLabel(rarity = item.rarity, fontSize = 11.sp)
                            }
                            Text(
                                text = item.description,
                                color = if (isThreadFrame) Color(0xFFD4D4D8) else textMuted,
                                fontSize = 11.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (owned) "Unlocked · ${item.unlockLabel()}" else "Locked · ${item.unlockLabel()}",
                                color = if (owned) Color(0xFF4ADE80) else Color(0xFFA1A1AA),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (!owned && item.unlockType == "purchase" && item.price > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isThreadFrame) Color(0x990D0D12) else Color.Transparent)
                                    .border(1.dp, (if (isThreadFrame) Color.White else colors.textPrimary).copy(alpha = 0.65f), CircleShape)
                                    .clickable {
                                        previewItemId = item.id
                                        confirmPurchaseItem = item
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    ZenkaiCoinIcon(size = 13.dp)
                                    Text("${item.price} ZC", color = if (isThreadFrame) Color.White else textPrimary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        } else if (!owned) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = if (isThreadFrame) Color(0xFFA1A1AA) else textMuted, modifier = Modifier.size(13.dp))
                                Text("Locked", color = if (isThreadFrame) Color(0xFFA1A1AA) else textMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isEquipped) (if (isThreadFrame) Color(0x880D0D12) else Color.Transparent) else colors.accent)
                                    .then(
                                        if (isEquipped) Modifier.border(1.dp, (if (isThreadFrame) Color.White else colors.textPrimary).copy(alpha = 0.55f), CircleShape)
                                        else Modifier
                                    )
                                    .clickable(enabled = !isBusy) {
                                        busyItemId = item.id
                                        scope.launch {
                                            val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken().orEmpty()
                                            val nextId = if (isEquipped) null else item.id
                                            val res = CosmeticRepository.equipCosmetic(context, token, userId, item.category, nextId)
                                            busyItemId = null
                                            res.onSuccess { updated ->
                                                bundle = currentBundle.copy(customization = updated)
                                                previewItemId = nextId
                                                onCustomizationUpdated?.invoke(updated)
                                                Toast.makeText(
                                                    context,
                                                    if (nextId == null) "Unequipped ${item.name}" else "Equipped ${item.name}",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, err.message ?: "Failed to equip", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                } else if (isEquipped) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = if (isThreadFrame) Color.White else textPrimary, modifier = Modifier.size(13.dp))
                                        Text("Equipped", color = if (isThreadFrame) Color.White else textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Text("Equip", color = colors.onAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (isThreadFrame) {
                    ThreadFrameContainer(
                        decorationId = item.id,
                        baseBackground = Color(0xFF0D0D11),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isEquipped || isPreviewing) {
                                    Modifier.border(
                                        1.5.dp,
                                        if (isEquipped) Color.White else colors.accent,
                                        RoundedCornerShape(16.dp)
                                    )
                                } else Modifier
                            )
                            .clickable { previewItemId = item.id }
                    ) {
                        itemContent()
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isPreviewing) Color(0xFF17171D) else Color(0xFF111115))
                            .border(
                                1.dp,
                                if (isEquipped) Color.White else if (isPreviewing) colors.accent else Color(0xFF1E1E26),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { previewItemId = item.id }
                    ) {
                        itemContent()
                    }
                }
            }
        }
    }

    confirmPurchaseItem?.let { target ->
        val remaining = coinBalance - target.price
        val canAfford = remaining >= 0
        AlertDialog(
            onDismissRequest = { if (!purchaseBusy) confirmPurchaseItem = null },
            containerColor = Color(0xFF121216),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZenkaiCoinIcon(size = 20.dp)
                    Text("Confirm Purchase", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(target.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    AnimatedRarityLabel(rarity = target.rarity, fontSize = 11.5.sp)
                    Text(target.description, color = Color(0xFFA1A1AA), fontSize = 12.5.sp)
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Price", color = Color(0xFF9CA3AF), fontSize = 12.5.sp)
                        Text("${target.price} ZC", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Current Balance", color = Color(0xFF9CA3AF), fontSize = 12.5.sp)
                        Text("$coinBalance ZC", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Remaining Balance", color = Color(0xFF9CA3AF), fontSize = 12.5.sp)
                        Text(
                            text = if (canAfford) "$remaining ZC" else "Insufficient Zenkai Coins",
                            color = if (canAfford) Color(0xFF4ADE80) else Color(0xFFF43F5E),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                    }
                }
            },
            confirmButton = {
                if (canAfford) {
                    Button(
                        onClick = {
                            if (purchaseBusy) return@Button
                            purchaseBusy = true
                            scope.launch {
                                val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken().orEmpty()
                                val res = WalletRepository.purchaseCosmetic(context, token, userId, target.id)
                                purchaseBusy = false
                                res.onSuccess { p ->
                                    coinBalance = p.balance
                                    bundle = currentBundle.copy(ownedIds = currentBundle.ownedIds + target.id)
                                    previewItemId = target.id
                                    confirmPurchaseItem = null
                                    Toast.makeText(context, "Purchased ${target.name}!", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Purchase failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = !purchaseBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = CircleShape
                    ) {
                        Text(if (purchaseBusy) "Processing..." else "Purchase (${target.price} ZC)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                } else if (onOpenWallet != null) {
                    Button(
                        onClick = {
                            confirmPurchaseItem = null
                            onOpenWallet()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = CircleShape
                    ) {
                        Text("Open Wallet", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!purchaseBusy) confirmPurchaseItem = null }) {
                    Text("Cancel", color = Color(0xFF9CA3AF))
                }
            }
        )
    }
}
