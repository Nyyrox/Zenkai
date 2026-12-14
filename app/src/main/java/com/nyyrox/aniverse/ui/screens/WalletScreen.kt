package com.nyyrox.aniverse.ui.screens

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.data.economy.RewardedAdLoadState
import com.nyyrox.aniverse.data.economy.RewardedAdProvider
import com.nyyrox.aniverse.data.economy.RewardedAdShowResult
import com.nyyrox.aniverse.data.economy.StartIoRewardedAdProvider
import com.nyyrox.aniverse.data.economy.WalletRepository
import com.nyyrox.aniverse.data.economy.WalletSummary
import com.nyyrox.aniverse.data.economy.WalletTransaction
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.ui.components.MonetagWebAdDialog
import com.nyyrox.aniverse.ui.components.ZenkaiCoinIcon
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@Composable
fun WalletScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onOpenMarketplace: () -> Unit,
    adProvider: RewardedAdProvider? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalAppColors.current
    val activeAdProvider = remember(adProvider, context) {
        adProvider ?: StartIoRewardedAdProvider.getInstance(context)
    }
    val userId = (vm.authState as? AuthState.LoggedIn)?.userId ?: vm.supabaseRepo.getCurrentUserId().orEmpty()

    var summary by remember { mutableStateOf<WalletSummary?>(null) }
    var transactions by remember { mutableStateOf<List<WalletTransaction>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var txOffset by remember { mutableIntStateOf(0) }
    var isWatchingAd by remember { mutableStateOf(false) }
    var showMonetagWebAd by remember { mutableStateOf(false) }
    var redeemCodeInput by remember { mutableStateOf("") }
    var isRedeeming by remember { mutableStateOf(false) }
    var redeemStatusMsg by remember { mutableStateOf<String?>(null) }
    var redeemIsError by remember { mutableStateOf(false) }
    val adLoadState by activeAdProvider.loadState.collectAsState()

    fun loadWallet(append: Boolean = false) {
        scope.launch {
            if (!append) {
                isLoading = true
                txOffset = 0
            } else {
                isLoadingMore = true
            }
            errorMsg = null
            val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
            if (token.isNullOrBlank() || userId.isBlank()) {
                isLoading = false
                isLoadingMore = false
                errorMsg = "Sign in to view your Zenkai Wallet."
                return@launch
            }
            val nextOffset = if (append) transactions.size else 0
            val res = WalletRepository.fetchWalletSummary(context, token, userId, limit = 25, offset = nextOffset)
            isLoading = false
            isLoadingMore = false
            res.onSuccess { w ->
                summary = w
                if (append) {
                    val existingIds = transactions.map { it.id }.toSet()
                    val fresh = w.transactions.filterNot { it.id in existingIds }
                    transactions = transactions + fresh
                } else {
                    transactions = w.transactions
                }
                hasMore = w.transactions.size >= 25
                txOffset = transactions.size
            }.onFailure { err ->
                errorMsg = err.message ?: "Could not load wallet"
            }
        }
    }

    LaunchedEffect(userId) {
        loadWallet(append = false)
        if (userId.isNotBlank()) activeAdProvider.preload(userId)
    }

    fun claimAdReward(provider: String, rewardId: String) {
        scope.launch {
            val token = vm.supabaseRepo.getValidAuthToken()
                ?: vm.supabaseRepo.getAuthToken().orEmpty()
            val claimRes = WalletRepository.claimRewardedAd(
                context = context,
                token = token,
                provider = provider,
                rewardId = rewardId
            )
            claimRes.onSuccess { claimed ->
                val msg = when {
                    claimed.credited -> "+${claimed.rewardAmount} ZC credited!"
                    claimed.pendingSsv -> "Ad completed — verifying reward..."
                    claimed.duplicate -> "Reward already claimed."
                    else -> "Reward processed."
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Failed to claim reward", Toast.LENGTH_SHORT).show()
            }
            loadWallet(append = false)
        }
    }

    val balanceFormatted = NumberFormat.getNumberInstance(Locale.US).format(summary?.balance ?: 0)
    val cfg = summary?.config

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Clean transparent header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Spacer(Modifier.width(4.dp))
                Text("Zenkai Wallet", color = colors.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
            }
            IconButton(onClick = { loadWallet(append = false) }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = colors.textMuted)
            }
        }

        if (isLoading && summary == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent, strokeWidth = 2.5.dp)
            }
        } else if (errorMsg != null && summary == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(errorMsg ?: "Wallet unavailable", color = colors.textMuted, fontSize = 13.5.sp)
                    OutlinedButton(
                        onClick = { loadWallet(append = false) },
                        border = BorderStroke(1.dp, colors.glass.border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = colors.textPrimary
                        ),
                        shape = CircleShape
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. Balance Section (minimal, clean surface + transparent outlined Marketplace action)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.glass.border, RoundedCornerShape(18.dp))
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "AVAILABLE BALANCE",
                            color = colors.textMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ZenkaiCoinIcon(size = 32.dp)
                            Text(
                                text = "$balanceFormatted ZC",
                                color = colors.textPrimary,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenMarketplace,
                            border = BorderStroke(1.dp, colors.glass.border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.Transparent,
                                contentColor = colors.textPrimary
                            ),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Browse Cosmetic Marketplace", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                // 2. Earn Section (Unity Rewarded Ads)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.glass.border, RoundedCornerShape(18.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Earn Zenkai Coins", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            if (cfg != null) {
                                Text(
                                    text = "${cfg.todayAdClaims}/${cfg.dailyAdLimit} today",
                                    color = colors.textMuted,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        HorizontalDivider(color = colors.glass.border)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.PlayCircle, contentDescription = null, tint = colors.accent, modifier = Modifier.size(28.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Watch Rewarded Ad (+${cfg?.rewardedAdAmount ?: 20} ZC)",
                                    color = colors.textPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                val statusSub = when (adLoadState) {
                                    is RewardedAdLoadState.Unavailable -> "Standard ad unavailable · Web ad ready"
                                    RewardedAdLoadState.Loading -> "Loading advertisement..."
                                    RewardedAdLoadState.Ready -> "Ad ready · Verified server-side"
                                    RewardedAdLoadState.Idle -> "Server-verified reward"
                                }
                                Text(
                                    text = statusSub,
                                    color = colors.textMuted,
                                    fontSize = 11.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = {
                                    if (isWatchingAd || showMonetagWebAd) return@Button
                                    if (adLoadState is RewardedAdLoadState.Unavailable) {
                                        activeAdProvider.preload(userId)
                                        showMonetagWebAd = true
                                        return@Button
                                    }
                                    isWatchingAd = true
                                    scope.launch {
                                        val act = context as? Activity
                                        val result = activeAdProvider.show(act, userId)
                                        isWatchingAd = false
                                        when (result) {
                                            is RewardedAdShowResult.VerifiedCallbackPending -> {
                                                claimAdReward(result.provider, result.rewardId)
                                            }
                                            RewardedAdShowResult.DismissedBeforeReward -> {
                                                Toast.makeText(context, "Ad dismissed early. No coins awarded.", Toast.LENGTH_SHORT).show()
                                            }
                                            is RewardedAdShowResult.Failed -> {
                                                // Redirect to Monetag web ad when Start.io has no ads available
                                                activeAdProvider.preload(userId)
                                                showMonetagWebAd = true
                                            }
                                        }
                                    }
                                },
                                enabled = !isWatchingAd && (cfg?.rewardedAdsEnabled != false) && ((cfg?.todayAdClaims ?: 0) < (cfg?.dailyAdLimit ?: 10)),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Text(if (isWatchingAd) "..." else "Watch", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 2b. Redeem Code Card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.glass.border, RoundedCornerShape(18.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                            Text("Redeem Code", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "Enter a Zenkai promo code to claim Zenkai Coins or exclusive cosmetics.",
                            color = colors.textMuted,
                            fontSize = 11.5.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = redeemCodeInput,
                                onValueChange = {
                                    redeemCodeInput = it.uppercase().take(32)
                                    redeemStatusMsg = null
                                },
                                placeholder = {
                                    Text("ENTER CODE", color = colors.textMuted, fontSize = 12.5.sp)
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = colors.textPrimary,
                                    unfocusedTextColor = colors.textPrimary,
                                    focusedBorderColor = colors.accent,
                                    unfocusedBorderColor = colors.glass.border,
                                    cursorColor = colors.accent
                                )
                            )
                            Button(
                                onClick = {
                                    if (isRedeeming || redeemCodeInput.isBlank()) return@Button
                                    isRedeeming = true
                                    redeemStatusMsg = null
                                    scope.launch {
                                        val token = vm.supabaseRepo.getValidAuthToken()
                                            ?: vm.supabaseRepo.getAuthToken().orEmpty()
                                        val res = WalletRepository.redeemCode(context, token, redeemCodeInput)
                                        isRedeeming = false
                                        res.onSuccess { claimed ->
                                            redeemCodeInput = ""
                                            val parts = buildList {
                                                if (claimed.coinAmount > 0) add("+${claimed.coinAmount} ZC")
                                                if (!claimed.cosmeticName.isNullOrBlank()) add("Unlocked ${claimed.cosmeticName}")
                                                else if (!claimed.cosmeticId.isNullOrBlank()) add("Unlocked cosmetic")
                                            }
                                            val msg = if (parts.isNotEmpty()) parts.joinToString(" · ") else "Code redeemed!"
                                            redeemIsError = false
                                            redeemStatusMsg = msg
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                            if (!claimed.cosmeticId.isNullOrBlank() && userId.isNotBlank() && token.isNotBlank()) {
                                                com.nyyrox.aniverse.data.cosmetics.CosmeticRepository.syncAndFetch(context, token, userId)
                                            }
                                            loadWallet(append = false)
                                        }.onFailure { err ->
                                            val errText = err.message ?: "Invalid or expired redeem code"
                                            redeemIsError = true
                                            redeemStatusMsg = errText
                                            Toast.makeText(context, errText, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                enabled = !isRedeeming && redeemCodeInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(if (isRedeeming) "..." else "Redeem", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        redeemStatusMsg?.let { statusText ->
                            Text(
                                text = statusText,
                                color = if (redeemIsError) Color(0xFFF87171) else Color(0xFF4ADE80),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // 3. Transaction History Header
                item {
                    Text("Transaction History", color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }

                if (transactions.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("No transactions yet", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            Text("Earned and spent Zenkai Coins will appear here.", color = colors.textMuted, fontSize = 12.sp)
                        }
                    }
                } else {
                    items(transactions, key = { it.id }) { tx ->
                        val isEarn = tx.amount > 0
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ZenkaiCoinIcon(size = 20.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = tx.description,
                                        color = colors.textPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${tx.source.replace('_', ' ').replaceFirstChar { it.uppercase() }} · ${tx.createdAt.take(16).replace('T', ' ')}",
                                        color = colors.textMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (isEarn) "+${tx.amount} ZC" else "${tx.amount} ZC",
                                        color = if (isEarn) Color(0xFF4ADE80) else colors.accent,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "Bal: ${tx.balanceAfter} ZC",
                                        color = colors.textMuted,
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                            HorizontalDivider(color = colors.glass.border.copy(alpha = 0.5f))
                        }
                    }

                    if (hasMore) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                TextButton(
                                    onClick = { loadWallet(append = true) },
                                    enabled = !isLoadingMore
                                ) {
                                    Text(
                                        text = if (isLoadingMore) "Loading..." else "Load Older Transactions",
                                        color = colors.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Information Note (clean, borderless)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(17.dp))
                        Text(
                            text = "Zenkai Coins (ZC) are an independent virtual in-app currency used to unlock cosmetic frames, backgrounds, and nameplates. XP and Levels remain completely separate.",
                            color = colors.textMuted,
                            fontSize = 11.5.sp,
                            lineHeight = 16.5.sp
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }

        if (showMonetagWebAd) {
            MonetagWebAdDialog(
                rewardAmount = cfg?.rewardedAdAmount ?: 20,
                onRewardCompleted = { rewardId ->
                    showMonetagWebAd = false
                    claimAdReward("monetag", rewardId)
                },
                onDismissBeforeReward = {
                    showMonetagWebAd = false
                    Toast.makeText(context, "Ad dismissed early. No coins awarded.", Toast.LENGTH_SHORT).show()
                },
                onLoadFailed = { msg ->
                    showMonetagWebAd = false
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}
