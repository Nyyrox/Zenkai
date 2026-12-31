package com.nyyrox.aniverse.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.offset
import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nyyrox.aniverse.data.music.MonochromeSessionManager
import com.nyyrox.aniverse.data.music.MusicRepository
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Runs the check passively off screen without interrupting playback with a modal dialog. */
@Composable
internal fun MonochromeAutoVerify(enabled: Boolean) {
    val valid by MonochromeSessionManager.hasValidSession.collectAsState()
    if (valid || !enabled) return
    // ponytail: off screen rather than a headless service; nothing is auto-clicked
    TurnstileWebView(Modifier.offset(x = (-2000).dp).size(300.dp, 110.dp))
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun TurnstileWebView(
    modifier: Modifier,
    onStatus: (String, Boolean) -> Unit = { _, _ -> },
    onVerified: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var isExchanging by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        while (true) {
            delay(400L)
            if (isExchanging) continue
            wv.evaluateJavascript(
                "(function(){var el=document.querySelector('[name=\"cf-turnstile-response\"]');return el?el.value:'';})()"
            ) { raw ->
                val token = raw?.trim()?.removeSurrounding("\"")?.trim().orEmpty()
                if (token.length > 10 && !isExchanging) {
                    isExchanging = true
                    onStatus("Activating lossless session...", true)
                    scope.launch {
                        val ok = MonochromeSessionManager.exchangeTurnstileToken(
                            turnstileToken = token,
                            client = ZenkaiPlayerEngine.sharedOkHttpClient,
                        )
                        if (ok) {
                            MusicRepository.refreshCurrentTrackSource()
                            onVerified()
                        } else {
                            isExchanging = false
                            onStatus("Verification failed, please try again", false)
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(AndroidColor.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = WebViewClient()
                loadUrl(MonochromeSessionManager.CHALLENGE_URL)
                webViewRef = this
            }
        },
        modifier = modifier,
    )
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonochromeVerifySheet(
    onDismiss: () -> Unit,
    onVerified: () -> Unit = {},
) {
    var statusText by remember { mutableStateOf("Checking...") }
    var isExchanging by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0A0A0D),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Monochrome Lossless (FLAC)",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Tap the check below if shown to unlock lossless FLAC (~40 min session)",
                        color = Color(0x99FFFFFF),
                        fontSize = 12.sp,
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("Close", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF141519)),
                contentAlignment = Alignment.Center,
            ) {
                TurnstileWebView(
                    modifier = Modifier.fillMaxWidth().height(110.dp),
                    onStatus = { text, busy -> statusText = text; isExchanging = busy },
                    onVerified = { onVerified(); onDismiss() },
                )
                if (isExchanging) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color(0xCC0A0A0D)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Text(
                text = statusText,
                color = Color(0x88FFFFFF),
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}
