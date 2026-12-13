package com.nyyrox.aniverse.ui.screens

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import com.nyyrox.aniverse.data.economy.UnconfiguredRewardedAdProvider
import com.nyyrox.aniverse.data.economy.WalletRepository
import com.nyyrox.aniverse.data.economy.WalletSummary
import com.nyyrox.aniverse.data.economy.WalletTransaction
import com.nyyrox.aniverse.data.supabase.AuthState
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
    adProvider: RewardedAdProvider = UnconfiguredRewardedAdProvider,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalAppColors.current
    val userId = (vm.authState as? AuthState.LoggedIn)?.userId ?: vm.supabaseRepo.getCurrentUserId().orEmpty()

    var summary by remember { mutableStateOf<WalletSummary?>(null) }
    var transactions by remember { mutableStateOf<List<WalletTransaction>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var txOffset by remember { mutableIntStateOf(0) }
    var isWatchingAd by remember { mutableStateOf(false) }
    val adLoadState by adProvider.loadState.collectAsState()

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
        if (userId.isNotBlank()) adProvider.preload(userId)
    }

    val balanceFormatted = NumberFormat.getNumberInstance(Locale.US).format(summary?.balance ?: 0)
    val cfg = summary?.config

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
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
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(4.dp))
                Text("Zenkai Wallet", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            }
            IconButton(onClick = { loadWallet(append = false) }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color(0xFFA1A1AA))
            }
        }

        if (isLoading && summary == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent, strokeWidth = 2.5.dp)
            }
        } else if (errorMsg != null && summary == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Text(errorMsg ?: "Wallet unavailable", color = Color(0xFFA1A1AA), fontSize = 13.5.sp)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { loadWallet(append = false) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = CircleShape
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Balance Section
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF0E0E13))
                            .border(1.dp, Color(0xFF1E1E26), RoundedCornerShape(18.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("AVAILABLE BALANCE", color = Color(0xFF71717A), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ZenkaiCoinIcon(size = 30.dp)
                            Text(
                                text = "$balanceFormatted ZC",
                                color = Color.White,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenMarketplace,
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Marketplace", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }

                // 2. Earn Section (Rewarded Ads)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF0E0E13))
                            .border(1.dp, Color(0xFF1E1E26), RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Earn Zenkai Coins", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            if (cfg != null) {
                                Text(
                                    text = "${cfg.todayAdClaims}/${cfg.dailyAdLimit} today",
                                    color = Color(0xFFA1A1AA),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF15151C))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.PlayCircle, contentDescription = null, tint = Color(0xFFF43F5E), modifier = Modifier.size(30.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Watch Rewarded Ad (+${cfg?.rewardedAdAmount ?: 20} ZC)",
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                val statusSub = when (val st = adLoadState) {
                                    is RewardedAdLoadState.Unavailable -> st.reason
                                    RewardedAdLoadState.Loading -> "Loading advertisement..."
                                    RewardedAdLoadState.Ready -> "Ad ready · Verified server-side"
                                    RewardedAdLoadState.Idle -> "Server-verified reward"
                                }
                                Text(statusSub, color = Color(0xFF9CA3AF), fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = {
                                    if (isWatchingAd) return@Button
                                    isWatchingAd = true
                                    scope.launch {
                                        val act = context as? Activity
                                        val result = adProvider.show(act, userId)
                                        isWatchingAd = false
                                        when (result) {
                                            is RewardedAdShowResult.VerifiedCallbackPending -> {
                                                Toast.makeText(context, "Ad completed — awaiting server verification...", Toast.LENGTH_SHORT).show()
                                                loadWallet(append = false)
                                            }
                                            RewardedAdShowResult.DismissedBeforeReward -> {
                                                Toast.makeText(context, "Ad dismissed early. No coins awarded.", Toast.LENGTH_SHORT).show()
                                            }
                                            is RewardedAdShowResult.Failed -> {
                                                Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                },
                                enabled = !isWatchingAd && (cfg?.rewardedAdsEnabled != false) && ((cfg?.todayAdClaims ?: 0) < (cfg?.dailyAdLimit ?: 10)),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF43F5E), contentColor = Color.White),
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(if (isWatchingAd) "..." else "Watch", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 3. Transaction History Header
                item {
                    Text("Transaction History", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }

                if (transactions.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0E0E13))
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("No transactions yet", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            Spacer(Modifier.height(4.dp))
                            Text("Earned and spent Zenkai Coins will appear here.", color = Color(0xFF71717A), fontSize = 12.sp)
                        }
                    }
                } else {
                    items(transactions, key = { it.id }) { tx ->
                        val isEarn = tx.amount > 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0E0E13))
                                .border(1.dp, Color(0xFF1A1A22), RoundedCornerShape(14.dp))
                                .padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ZenkaiCoinIcon(size = 20.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.description,
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${tx.source.replace('_', ' ').replaceFirstChar { it.uppercase() }} · ${tx.createdAt.take(16).replace('T', ' ')}",
                                    color = Color(0xFF71717A),
                                    fontSize = 11.sp
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (isEarn) "+${tx.amount} ZC" else "${tx.amount} ZC",
                                    color = if (isEarn) Color(0xFF4ADE80) else Color(0xFFF43F5E),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Bal: ${tx.balanceAfter} ZC",
                                    color = Color(0xFF71717A),
                                    fontSize = 10.5.sp
                                )
                            }
                        }
                    }

                    if (hasMore) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Button(
                                    onClick = { loadWallet(append = true) },
                                    enabled = !isLoadingMore,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15151C), contentColor = Color.White),
                                    shape = CircleShape
                                ) {
                                    Text(if (isLoadingMore) "Loading..." else "Load Older Transactions", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // 4. Information Card
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0E0E13))
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFF71717A), modifier = Modifier.size(18.dp))
                        Text(
                            text = "Zenkai Coins (ZC) are an independent virtual in-app currency used to unlock cosmetic frames, backgrounds, and nameplates. XP and Levels remain completely separate.",
                            color = Color(0xFF9CA3AF),
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
