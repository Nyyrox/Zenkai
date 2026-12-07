package com.nyyrox.aniverse.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import com.nyyrox.aniverse.data.supabase.SupabaseManager
import com.nyyrox.aniverse.ui.components.decorations.ApngDecorationImage
import com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ══════════════════════════════════════════════════════════════════════════════
 * WEBRTC VOICE CALL SCREEN — LUXURY DARK HUD MATCHING CALLPAGE.TSX
 * ══════════════════════════════════════════════════════════════════════════════
 * Provides real WebRTC peer-to-peer voice calling with STUN relay and Supabase
 * Realtime signaling channels (matching web app webrtcVoiceCall.ts).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VoiceCallScreen(
    callId: String,
    partnerId: String,
    partnerName: String,
    partnerAvatarUrl: String?,
    partnerFrameUrl: String?,
    partnerTextEffectId: String?,
    partnerFontId: String?,
    partnerColorId: String?,
    isCaller: Boolean,
    myUserId: String,
    myUsername: String,
    myDisplayName: String,
    myAvatarUrl: String?,
    onEndCall: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var callStatus by remember { mutableStateOf(if (isCaller) "calling" else "incoming") }
    var durationSeconds by remember { mutableIntStateOf(0) }
    var isMuted by remember { mutableStateOf(false) }
    var isSpeakerOn by remember { mutableStateOf(false) }
    var isRemoteMuted by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var hasMicPermission by remember { mutableStateOf(false) }

    // Audio Manager for Speakerphone
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    // Microphone Permission Launcher
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            webViewRef?.evaluateJavascript("window.callEngine && window.callEngine.acquireMic()", null)
        }
    }

    LaunchedEffect(Unit) {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        hasMicPermission = granted
        if (!granted) {
            micPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }

    // Periodic duration timer when connected
    LaunchedEffect(callStatus) {
        if (callStatus == "connected") {
            while (callStatus == "connected") {
                delay(1000)
                durationSeconds++
            }
        }
    }

    // Clean up audio mode on exit
    DisposableEffect(Unit) {
        onDispose {
            try {
                audioManager.mode = AudioManager.MODE_NORMAL
                audioManager.isSpeakerphoneOn = false
            } catch (_: Exception) {}
        }
    }

    // Call bridge interface
    val bridge = remember {
        object {
            @JavascriptInterface
            fun onCallStatusChanged(newStatus: String) {
                scope.launch {
                    callStatus = newStatus
                    if (newStatus == "connected") {
                        try {
                            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                        } catch (_: Exception) {}
                    } else if (newStatus == "ended") {
                        onEndCall(durationSeconds)
                    }
                }
            }

            @JavascriptInterface
            fun onCallTimerTick(sec: Int) {
                scope.launch {
                    if (sec > durationSeconds) durationSeconds = sec
                }
            }

            @JavascriptInterface
            fun onRemoteMutedChanged(muted: Boolean) {
                scope.launch { isRemoteMuted = muted }
            }

            @JavascriptInterface
            fun onCallEnded(reason: String) {
                scope.launch {
                    callStatus = "ended"
                    onEndCall(durationSeconds)
                }
            }
        }
    }

    // WebRTC HTML payload matching Zenkai webapp webrtcVoiceCall.ts
    val htmlContent = remember(callId, partnerId, isCaller) {
        buildWebRtcCallHtml(
            supabaseUrl = SupabaseManager.SUPABASE_URL,
            supabaseKey = SupabaseManager.ANON_KEY,
            callId = callId,
            partnerId = partnerId,
            isCaller = isCaller,
            myUserId = myUserId,
            myUsername = myUsername,
            myDisplayName = myDisplayName,
            myAvatarUrl = myAvatarUrl
        )
    }

    // Concentric breathing pulse animation around avatar
    val infiniteTransition = rememberInfiniteTransition(label = "VoicePulse")
    val pulseScale1 by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "PulseScale1"
    )
    val pulseAlpha1 by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "PulseAlpha1"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF090B0E))
    ) {
        // Invisible WebRTC Engine WebView
        AndroidView(
            modifier = Modifier.size(1.dp),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.cacheMode = WebSettings.LOAD_DEFAULT

                    webChromeClient = object : WebChromeClient() {
                        override fun onPermissionRequest(request: PermissionRequest) {
                            request.grant(request.resources)
                        }
                    }

                    addJavascriptInterface(bridge, "AndroidCallBridge")
                    loadDataWithBaseURL(com.nyyrox.aniverse.BuildConfig.SITE_URL.ifBlank { "https://localhost" }, htmlContent, "text/html", "UTF-8", null)
                    webViewRef = this
                }
            }
        )

        // Ambient Dark Glow Behind Content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            when (callStatus) {
                                "connected" -> Color(0x3310B981)
                                "calling", "ringing" -> Color(0x3338BDF8)
                                else -> Color(0x22E11D48)
                            },
                            Color.Transparent
                        ),
                        radius = 800f
                    )
                )
        )

        // Top Status & Minimize Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    webViewRef?.evaluateJavascript("window.callEngine && window.callEngine.endCall()", null)
                    onEndCall(durationSeconds)
                },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0x22FFFFFF))
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x26FFFFFF))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "ZENKAI VOICE // SECURE P2P",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF94A3B8),
                    letterSpacing = 1.sp
                )
            }

            Spacer(Modifier.size(40.dp))
        }

        // Center Calling Identity & Animated Rings
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(170.dp),
                contentAlignment = Alignment.Center
            ) {
                // Outer Pulse Ring 1
                if (callStatus == "calling" || callStatus == "ringing" || callStatus == "connected") {
                    Box(
                        modifier = Modifier
                            .size(130.dp)
                            .scale(pulseScale1)
                            .clip(CircleShape)
                            .background(
                                (if (callStatus == "connected") Color(0xFF10B981) else Color(0xFF38BDF8))
                                    .copy(alpha = pulseAlpha1)
                            )
                    )
                }

                // Partner Avatar
                Box(
                    modifier = Modifier.size(108.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SubcomposeAsyncImage(
                        model = partnerAvatarUrl ?: ANILIST_TMDB_AVATARS[0],
                        contentDescription = partnerName,
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .border(
                                3.dp,
                                if (callStatus == "connected") Color(0xFF10B981) else Color(0x44FFFFFF),
                                CircleShape
                            ),
                        contentScale = ContentScale.Crop
                    )

                    if (!partnerFrameUrl.isNullOrBlank()) {
                        ApngDecorationImage(
                            url = partnerFrameUrl,
                            contentDescription = "Avatar Frame",
                            modifier = Modifier
                                .wrapContentSize(align = Alignment.Center, unbounded = true)
                                .requiredSize(124.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Partner Name (Equipped Custom Font & Effect)
            TextEffectRenderer(
                text = partnerName,
                effectId = partnerTextEffectId,
                fontId = partnerFontId,
                colorId = partnerColorId,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(8.dp))

            // Call Status Subtitle
            val statusDisplay = when (callStatus) {
                "calling" -> "Calling..."
                "ringing" -> "Ringing..."
                "connecting" -> "Establishing P2P Tunnel..."
                "connected" -> formatCallTimer(durationSeconds)
                "ended" -> "Call Ended"
                "incoming" -> "Incoming Voice Call"
                else -> callStatus.replaceFirstChar { it.uppercase() }
            }

            Text(
                text = statusDisplay,
                fontSize = if (callStatus == "connected") 20.sp else 14.sp,
                fontFamily = if (callStatus == "connected") FontFamily.Monospace else FontFamily.Default,
                fontWeight = if (callStatus == "connected") FontWeight.Black else FontWeight.SemiBold,
                color = when (callStatus) {
                    "connected" -> Color(0xFF34D399)
                    "calling", "ringing" -> Color(0xFF38BDF8)
                    else -> Color(0xFF94A3B8)
                }
            )

            if (isRemoteMuted) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Partner is muted",
                    fontSize = 11.sp,
                    color = Color(0xFFF59E0B)
                )
            }
        }

        // Bottom Controls HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 36.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (callStatus == "incoming") {
                // Incoming Call: Accept (Green) and Decline (Red)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Decline Button
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE11D48))
                            .clickable {
                                webViewRef?.evaluateJavascript("window.callEngine && window.callEngine.rejectCall()", null)
                                onEndCall(durationSeconds)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = "Decline", tint = Color.White, modifier = Modifier.size(28.dp))
                    }

                    // Accept Button
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981))
                            .clickable {
                                callStatus = "connecting"
                                webViewRef?.evaluateJavascript("window.callEngine && window.callEngine.acceptCall()", null)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = "Accept", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
            } else {
                // Active Call Controls Row - Instagram Ergonomic Dock Style
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(32.dp))
                        .background(Color(0xE6141824))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(32.dp))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Mute / Unmute
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (isMuted) Color(0xFFE11D48) else Color(0x22FFFFFF))
                                .border(1.dp, if (isMuted) Color(0xFFE11D48) else Color(0x33FFFFFF), CircleShape)
                                .clickable {
                                    isMuted = !isMuted
                                    webViewRef?.evaluateJavascript("window.callEngine && window.callEngine.setMuted($isMuted)", null)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = if (isMuted) "Unmute" else "Mute",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isMuted) "Unmute" else "Mute",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF94A3B8)
                        )
                    }

                    // Speakerphone Toggle
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (isSpeakerOn) Color.White else Color(0x22FFFFFF))
                                .border(1.dp, if (isSpeakerOn) Color.White else Color(0x33FFFFFF), CircleShape)
                                .clickable {
                                    isSpeakerOn = !isSpeakerOn
                                    try {
                                        audioManager.isSpeakerphoneOn = isSpeakerOn
                                    } catch (_: Exception) {}
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSpeakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeDown,
                                contentDescription = "Speakerphone",
                                tint = if (isSpeakerOn) Color.Black else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Speaker",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF94A3B8)
                        )
                    }

                    // Video Toggle
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0x22FFFFFF))
                                .border(1.dp, Color(0x33FFFFFF), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VideocamOff,
                                contentDescription = "Video",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Video",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF94A3B8)
                        )
                    }

                    // Hangup Button (Bold Red)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE11D48))
                                .clickable {
                                    webViewRef?.evaluateJavascript("window.callEngine && window.callEngine.endCall()", null)
                                    onEndCall(durationSeconds)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CallEnd,
                                contentDescription = "End Call",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "End",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE11D48)
                        )
                    }
                }
            }
        }
    }
}

/** Formats seconds into MM:SS */
private fun formatCallTimer(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return String.format("%02d:%02d", m, s)
}

/**
 * Builds self-contained WebRTC P2P Voice Client matching Zenkai Webapp webrtcVoiceCall.ts
 */
private fun buildWebRtcCallHtml(
    supabaseUrl: String,
    supabaseKey: String,
    callId: String,
    partnerId: String,
    isCaller: Boolean,
    myUserId: String,
    myUsername: String,
    myDisplayName: String,
    myAvatarUrl: String?
): String {
    return """
    <!DOCTYPE html>
    <html>
    <head>
      <meta charset="utf-8">
      <title>Zenkai WebRTC Call Engine</title>
      <script src="https://cdn.jsdelivr.net/npm/@supabase/supabase-js@2"></script>
    </head>
    <body style="background:#000; color:#fff;">
      <audio id="remoteAudio" autoplay playsinline></audio>
      <script>
        const RTC_CONFIG = {
          iceServers: [
            { urls: 'stun:stun.l.google.com:19302' },
            { urls: 'stun:stun1.l.google.com:19302' }
          ]
        };

        class ZenkaiWebRtcCall {
          constructor() {
            this.callId = "$callId";
            this.partnerId = "$partnerId";
            this.isCaller = $isCaller;
            this.myUser = {
              id: "$myUserId",
              username: "$myUsername",
              displayName: "$myDisplayName",
              avatar: "${myAvatarUrl ?: ""}"
            };
            this.pc = null;
            this.localStream = null;
            this.remoteAudio = document.getElementById('remoteAudio');
            this.client = window.supabase ? window.supabase.createClient("$supabaseUrl", "$supabaseKey") : null;
            this.channel = null;
            this.init();
          }

          notify(status) {
            if (window.AndroidCallBridge) {
              window.AndroidCallBridge.onCallStatusChanged(status);
            }
          }

          async init() {
            try {
              if (this.client) {
                const chanName = 'call_session_' + this.callId;
                this.channel = this.client.channel(chanName, { config: { broadcast: { self: false } } });

                this.channel.on('broadcast', { event: 'call:accepted' }, async () => {
                  if (this.isCaller) {
                    this.notify('connecting');
                    await this.createAndSendOffer();
                  }
                });

                this.channel.on('broadcast', { event: 'signal:offer' }, async ({ payload }) => {
                  if (!this.isCaller && payload && payload.sdp) {
                    await this.handleRemoteOffer(payload.sdp);
                  }
                });

                this.channel.on('broadcast', { event: 'signal:answer' }, async ({ payload }) => {
                  if (this.isCaller && payload && payload.sdp && this.pc) {
                    try {
                      await this.pc.setRemoteDescription(new RTCSessionDescription(payload.sdp));
                      this.notify('connected');
                    } catch (e) { console.warn(e); }
                  }
                });

                this.channel.on('broadcast', { event: 'signal:candidate' }, async ({ payload }) => {
                  if (payload && payload.candidate && this.pc) {
                    try {
                      await this.pc.addIceCandidate(new RTCIceCandidate(payload.candidate));
                    } catch (e) { console.warn(e); }
                  }
                });

                this.channel.on('broadcast', { event: 'call:ended' }, () => {
                  this.endCall(false);
                });

                this.channel.on('broadcast', { event: 'call:rejected' }, () => {
                  this.endCall(false);
                });

                await this.channel.subscribe(async (status) => {
                  if (status === 'SUBSCRIBED') {
                    if (this.isCaller) {
                      this.notify('calling');
                      await this.sendInviteAlert();
                    }
                  }
                });
              }

              await this.acquireMic();

              if (this.isCaller) {
                await this.setupPeerConnection();
              }
            } catch (err) {
              console.error('Call init error:', err);
            }
          }

          async sendInviteAlert() {
            try {
              const inviteChan = this.client.channel('call_invite_user_' + this.partnerId);
              await inviteChan.subscribe(async (s) => {
                if (s === 'SUBSCRIBED') {
                  await inviteChan.send({
                    type: 'broadcast',
                    event: 'incoming_call_invite',
                    payload: {
                      callId: this.callId,
                      caller: this.myUser
                    }
                  });
                  await this.client.removeChannel(inviteChan);
                }
              });
            } catch (e) { console.warn('Invite send error:', e); }
          }

          async acquireMic() {
            try {
              this.localStream = await navigator.mediaDevices.getUserMedia({ audio: true, video: false });
              if (this.pc && this.localStream) {
                this.localStream.getAudioTracks().forEach(track => {
                  this.pc.addTrack(track, this.localStream);
                });
              }
            } catch (err) {
              console.warn('Microphone access denied:', err);
            }
          }

          async setupPeerConnection() {
            this.pc = new RTCPeerConnection(RTC_CONFIG);

            this.pc.onicecandidate = (event) => {
              if (event.candidate && this.channel) {
                this.channel.send({
                  type: 'broadcast',
                  event: 'signal:candidate',
                  payload: { candidate: event.candidate }
                });
              }
            };

            this.pc.ontrack = (event) => {
              if (this.remoteAudio && event.streams && event.streams[0]) {
                this.remoteAudio.srcObject = event.streams[0];
                this.remoteAudio.play().catch(() => {});
                this.notify('connected');
              }
            };

            this.pc.onconnectionstatechange = () => {
              if (this.pc.connectionState === 'connected') {
                this.notify('connected');
              } else if (this.pc.connectionState === 'disconnected' || this.pc.connectionState === 'failed') {
                this.endCall(false);
              }
            };

            if (this.localStream) {
              this.localStream.getAudioTracks().forEach(track => {
                this.pc.addTrack(track, this.localStream);
              });
            }
          }

          async createAndSendOffer() {
            if (!this.pc) await this.setupPeerConnection();
            const offer = await this.pc.createOffer();
            await this.pc.setLocalDescription(offer);
            if (this.channel) {
              await this.channel.send({
                type: 'broadcast',
                event: 'signal:offer',
                payload: { sdp: offer }
              });
            }
          }

          async acceptCall() {
            this.notify('connecting');
            await this.setupPeerConnection();
            if (this.channel) {
              await this.channel.send({
                type: 'broadcast',
                event: 'call:accepted',
                payload: { by: this.myUser.id }
              });
            }
          }

          async handleRemoteOffer(offerSdp) {
            if (!this.pc) await this.setupPeerConnection();
            await this.pc.setRemoteDescription(new RTCSessionDescription(offerSdp));
            const answer = await this.pc.createAnswer();
            await this.pc.setLocalDescription(answer);
            if (this.channel) {
              await this.channel.send({
                type: 'broadcast',
                event: 'signal:answer',
                payload: { sdp: answer }
              });
            }
            this.notify('connected');
          }

          setMuted(muted) {
            if (this.localStream) {
              this.localStream.getAudioTracks().forEach(t => { t.enabled = !muted; });
            }
          }

          rejectCall() {
            if (this.channel) {
              this.channel.send({
                type: 'broadcast',
                event: 'call:rejected',
                payload: { by: this.myUser.id }
              });
            }
            this.endCall(false);
          }

          endCall(sendBroadcast = true) {
            if (sendBroadcast && this.channel) {
              this.channel.send({
                type: 'broadcast',
                event: 'call:ended',
                payload: { by: this.myUser.id }
              });
            }
            if (this.localStream) {
              this.localStream.getTracks().forEach(t => t.stop());
              this.localStream = null;
            }
            if (this.pc) {
              this.pc.close();
              this.pc = null;
            }
            if (window.AndroidCallBridge) {
              window.AndroidCallBridge.onCallEnded('ended');
            }
          }
        }

        window.callEngine = new ZenkaiWebRtcCall();
      </script>
    </body>
    </html>
    """.trimIndent()
}
