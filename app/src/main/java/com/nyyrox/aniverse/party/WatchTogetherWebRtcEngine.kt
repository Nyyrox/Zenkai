package com.nyyrox.aniverse.party

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * WebRTC PeerConnection + DataChannel ("zk-sync") + Voice Audio bridge for [WatchTogetherRoom].
 * Mirrors web `webrtcWatchTogether.ts` signaling & media negotiation so Android APK <-> Web
 * and APK <-> APK share direct P2P voice chat and DataChannel messaging with Supabase WebSocket fallback.
 */
class WatchTogetherWebRtcBridge(
    private val context: Context,
    private val room: WatchTogetherRoom,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    @Volatile
    private var webView: WebView? = null

    @Volatile
    private var pageLoaded = false

    private val openDcPeers = ConcurrentHashMap.newKeySet<String>()
    private val pendingJsQueue = mutableListOf<String>()

    @Synchronized
    fun attachWebView(wv: WebView) {
        this.webView = wv
        this.pageLoaded = false
    }

    @Synchronized
    fun onPageReady() {
        pageLoaded = true
        syncStateToJs()
        val queued = pendingJsQueue.toList()
        pendingJsQueue.clear()
        val wv = webView ?: return
        queued.forEach { js ->
            wv.post { wv.evaluateJavascript(js, null) }
        }
    }

    private fun evalJs(js: String) {
        val wv = webView
        if (wv != null && pageLoaded) {
            wv.post { wv.evaluateJavascript(js, null) }
        } else {
            synchronized(this) {
                if (pendingJsQueue.size < 120) pendingJsQueue.add(js)
            }
        }
    }

    fun syncStateToJs() {
        val peersArr = JSONArray()
        room.peers.value.forEach { p ->
            peersArr.put(
                JSONObject()
                    .put("peerId", p.peerId)
                    .put("isHost", p.isHost)
            )
        }
        val mutedArr = JSONArray()
        room.mutedPeers.forEach { mutedArr.put(it) }
        val initArgs = JSONObject()
            .put("selfPeerId", room.peerId)
            .put("isHost", room.isHost)
            .put("peers", peersArr)
            .put("mutedPeers", mutedArr)
        evalJs("window.wtRtc && window.wtRtc.syncPeers(${JSONObject.quote(initArgs.toString())});")
    }

    fun onRemoteSignalOffer(fromPeerId: String, sdpJson: JSONObject) {
        evalJs(
            "window.wtRtc && window.wtRtc.handleOffer(${JSONObject.quote(fromPeerId)}, ${sdpJson});"
        )
    }

    fun onRemoteSignalAnswer(fromPeerId: String, sdpJson: JSONObject) {
        evalJs(
            "window.wtRtc && window.wtRtc.handleAnswer(${JSONObject.quote(fromPeerId)}, ${sdpJson});"
        )
    }

    fun onRemoteSignalIce(fromPeerId: String, candidateJson: JSONObject) {
        evalJs(
            "window.wtRtc && window.wtRtc.handleIce(${JSONObject.quote(fromPeerId)}, ${candidateJson});"
        )
    }

    fun setMicEnabled(enabled: Boolean) {
        updateAudioMode(micActive = enabled, hasActiveRemoteSpeaker = room.hasRemoteActiveVoice())
        evalJs("window.wtRtc && window.wtRtc.setMicEnabled(${if (enabled) "true" else "false"});")
    }

    fun setPeerMuted(peerId: String, muted: Boolean) {
        evalJs("window.wtRtc && window.wtRtc.setPeerMuted(${JSONObject.quote(peerId)}, ${if (muted) "true" else "false"});")
    }

    fun unlockAudioPlayback() {
        evalJs("window.wtRtc && window.wtRtc.unlockAudio();")
    }

    /**
     * Attempts to send [envelopeJson] over open WebRTC DataChannels to all connected remote peers.
     * Returns true ONLY if at least 1 remote peer exists and every remote peer had an open DataChannel.
     */
    fun trySendViaDataChannels(envelopeJson: String, remotePeerIds: Set<String>): Boolean {
        if (remotePeerIds.isEmpty()) return false
        val openSet = openDcPeers
        val wv = webView
        if (wv == null || !pageLoaded || openSet.isEmpty()) return false
        val allCovered = remotePeerIds.all { it in openSet }
        val sentAny = remotePeerIds.any { it in openSet }
        if (sentAny) {
            evalJs("window.wtRtc && window.wtRtc.broadcastData(${JSONObject.quote(envelopeJson)});")
        }
        return allCovered
    }

    fun openDataChannelCount(): Int = openDcPeers.size

    fun isPeerDataChannelOpen(peerId: String): Boolean = peerId in openDcPeers

    fun updateAudioMode(micActive: Boolean, hasActiveRemoteSpeaker: Boolean) {
        val am = audioManager ?: return
        try {
            val needComm = micActive || hasActiveRemoteSpeaker
            if (needComm) {
                if (am.mode != AudioManager.MODE_IN_COMMUNICATION) {
                    am.mode = AudioManager.MODE_IN_COMMUNICATION
                }
                val externalOutputConnected = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { dev ->
                        dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            dev.type == AudioDeviceInfo.TYPE_USB_HEADSET
                    }
                } else {
                    @Suppress("DEPRECATION")
                    am.isWiredHeadsetOn || am.isBluetoothA2dpOn || am.isBluetoothScoOn
                }
                if (!externalOutputConnected) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val speaker = am.availableCommunicationDevices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                        }
                        if (speaker != null) am.setCommunicationDevice(speaker)
                    } else {
                        @Suppress("DEPRECATION")
                        am.isSpeakerphoneOn = true
                    }
                } else {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                        @Suppress("DEPRECATION")
                        am.isSpeakerphoneOn = false
                    }
                }
            } else {
                restoreNormalAudio()
            }
        } catch (_: Exception) {}
    }

    private fun restoreNormalAudio() {
        val am = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = false
            }
            if (am.mode != AudioManager.MODE_NORMAL) {
                am.mode = AudioManager.MODE_NORMAL
            }
        } catch (_: Exception) {}
    }

    @Synchronized
    fun destroy() {
        openDcPeers.clear()
        pendingJsQueue.clear()
        val wv = webView
        webView = null
        pageLoaded = false
        wv?.post {
            try {
                wv.evaluateJavascript("window.wtRtc && window.wtRtc.destroy();", null)
                wv.loadUrl("about:blank")
                wv.destroy()
            } catch (_: Exception) {}
        }
        restoreNormalAudio()
    }

    inner class JsInterface {
        @JavascriptInterface
        fun sendSignal(eventType: String, targetPeerId: String, payloadJson: String) {
            try {
                val obj = JSONObject(payloadJson)
                room.sendWebRtcSignalFromEngine(eventType, targetPeerId, obj)
            } catch (e: Exception) {
                android.util.Log.w("WtWebRtc", "sendSignal parse err: ${e.message}")
            }
        }

        @JavascriptInterface
        fun onDataChannelState(peerId: String, isOpen: Boolean) {
            if (isOpen) {
                openDcPeers.add(peerId)
            } else {
                openDcPeers.remove(peerId)
            }
            room.onDataChannelStateFromEngine(peerId, isOpen)
        }

        @JavascriptInterface
        fun onDataChannelMessage(fromPeerId: String, rawJson: String) {
            room.onDataChannelMessageFromEngine(fromPeerId, rawJson)
        }

        @JavascriptInterface
        fun onMicState(active: Boolean, errorMsg: String?) {
            room.onLocalMicStateFromEngine(active, errorMsg)
            updateAudioMode(micActive = active, hasActiveRemoteSpeaker = room.hasRemoteActiveVoice())
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WatchPartyVoiceBridge(party: WatchPartyController?) {
    if (party == null) return
    val context = LocalContext.current
    val peers by party.room.peers.collectAsState()
    val micActive by party.room.micActive.collectAsState()

    val bridge = remember(party.room) {
        WatchTogetherWebRtcBridge(context.applicationContext, party.room).also { b ->
            party.room.attachWebRtcBridge(b)
        }
    }

    val htmlContent = remember(party.room.peerId, party.roomId) {
        buildWatchTogetherWebRtcHtml()
    }

    LaunchedEffect(peers, bridge) {
        bridge.syncStateToJs()
        bridge.updateAudioMode(
            micActive = micActive,
            hasActiveRemoteSpeaker = peers.any { it.peerId != party.room.peerId && it.isMicActive && !it.isLocallyMuted }
        )
    }

    DisposableEffect(party.room) {
        onDispose {
            party.room.detachWebRtcBridge(bridge)
            bridge.destroy()
        }
    }

    // 1x1 persistent WebView kept mounted outside fullscreen/portrait transitions so calls never drop
    Box(
        modifier = Modifier
            .size(1.dp)
            .alpha(0f)
    ) {
        AndroidView(
            modifier = Modifier.size(1.dp),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    }
                    setLayerType(android.view.View.LAYER_TYPE_NONE, null)
                    webChromeClient = object : WebChromeClient() {
                        override fun onPermissionRequest(request: PermissionRequest?) {
                            request?.let { req ->
                                val grant = req.resources.filter {
                                    it == PermissionRequest.RESOURCE_AUDIO_CAPTURE
                                }.toTypedArray()
                                if (grant.isNotEmpty()) {
                                    req.grant(grant)
                                } else {
                                    req.deny()
                                }
                            }
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            bridge.onPageReady()
                        }
                    }
                    addJavascriptInterface(bridge.JsInterface(), "AndroidWtRtc")
                    bridge.attachWebView(this)
                    loadDataWithBaseURL(com.nyyrox.aniverse.BuildConfig.SITE_URL.ifBlank { "https://localhost/" }, htmlContent, "text/html", "UTF-8", null)
                }
            }
        )
    }
}

private fun buildWatchTogetherWebRtcHtml(): String = """
<!DOCTYPE html>
<html>
<head><meta charset="utf-8" /></head>
<body>
<script>
(() => {
  const RTC_CONFIG = {
    iceServers: [
      { urls: 'stun:stun.l.google.com:19302' },
      { urls: 'stun:stun1.l.google.com:19302' },
      { urls: 'stun:stun2.l.google.com:19302' },
      { urls: 'stun:stun3.l.google.com:19302' },
    ],
    iceCandidatePoolSize: 6,
  };

  class WtWebRtcEngine {
    constructor() {
      this.selfPeerId = '';
      this.isHost = false;
      this.peers = new Map();
      this.pcs = new Map();
      this.dcs = new Map();
      this.audioEls = new Map();
      this.mutedPeers = new Set();
      this.pendingIce = new Map();
      this.localStream = null;
      this.isMicActive = false;
      this.destroyed = false;
    }

    shouldInitiate(targetPeerId) {
      if (this.isHost) return true;
      const peer = this.peers.get(targetPeerId);
      if (peer && peer.isHost) return false;
      return this.selfPeerId < targetPeerId;
    }

    needsConnection(key) {
      const pc = this.pcs.get(key);
      return !pc || pc.connectionState === 'closed' || pc.connectionState === 'failed';
    }

    syncPeers(jsonStr) {
      if (this.destroyed) return;
      try {
        const data = JSON.parse(jsonStr);
        this.selfPeerId = data.selfPeerId || '';
        this.isHost = Boolean(data.isHost);
        this.mutedPeers = new Set(data.mutedPeers || []);

        const active = new Set();
        this.peers.clear();
        for (const p of (data.peers || [])) {
          if (!p.peerId || p.peerId === this.selfPeerId) continue;
          active.add(p.peerId);
          this.peers.set(p.peerId, p);
          if (this.needsConnection(p.peerId) && this.shouldInitiate(p.peerId)) {
            void this.initiatePeer(p.peerId);
          }
        }

        for (const key of Array.from(this.pcs.keys())) {
          if (!active.has(key)) {
            this.dropPeer(key);
          }
        }

        for (const [peerId, el] of this.audioEls.entries()) {
          el.muted = this.mutedPeers.has(peerId);
        }
      } catch (e) {}
    }

    dropPeer(key) {
      const pc = this.pcs.get(key);
      if (pc) {
        pc.onconnectionstatechange = null;
        pc.onicecandidate = null;
        pc.ontrack = null;
        pc.ondatachannel = null;
        try { pc.close(); } catch {}
        this.pcs.delete(key);
      }
      this.dcs.delete(key);
      this.pendingIce.delete(key);
      const el = this.audioEls.get(key);
      if (el) {
        try { el.pause(); el.srcObject = null; el.remove(); } catch {}
        this.audioEls.delete(key);
      }
      if (window.AndroidWtRtc) {
        window.AndroidWtRtc.onDataChannelState(key, false);
      }
    }

    allowSendingAudio(pc) {
      for (const t of pc.getTransceivers()) {
        if (!t.receiver.track || t.receiver.track.kind === 'audio') {
          if (t.direction === 'recvonly' || t.direction === 'inactive') {
            try { t.direction = 'sendrecv'; } catch {}
          }
        }
      }
    }

    async sendAudioTrack(pc, track, stream) {
      const senders = pc.getSenders();
      if (senders.some(s => s.track === track)) return;
      const emptySender = senders.find(s => !s.track);
      if (emptySender) {
        try {
          await emptySender.replaceTrack(track);
        } catch {
          pc.addTrack(track, stream);
        }
      } else {
        pc.addTrack(track, stream);
      }
      this.allowSendingAudio(pc);
    }

    silencePcAudio(pc) {
      for (const s of pc.getSenders()) {
        if (s.track && s.track.kind === 'audio') {
          void s.replaceTrack(null).catch(() => {});
        }
      }
    }

    async initiatePeer(targetPeerId) {
      try {
        this.dropPeer(targetPeerId);
        const pc = new RTCPeerConnection(RTC_CONFIG);
        this.pcs.set(targetPeerId, pc);

        if (this.localStream && this.localStream.getAudioTracks().length > 0) {
          this.localStream.getAudioTracks().forEach(track => pc.addTrack(track, this.localStream));
        } else {
          try { pc.addTransceiver('audio', { direction: 'sendrecv' }); } catch {}
        }

        const dc = pc.createDataChannel('zk-sync', { ordered: true });
        this.setupDataChannel(dc, targetPeerId);
        this.setupPcEvents(pc, targetPeerId);

        const offer = await pc.createOffer();
        await pc.setLocalDescription(offer);
        if (window.AndroidWtRtc) {
          window.AndroidWtRtc.sendSignal(
            'signal:offer',
            targetPeerId,
            JSON.stringify({ type: offer.type, sdp: offer.sdp })
          );
        }
      } catch (e) {}
    }

    async handleOffer(fromPeerId, sdpObj) {
      try {
        this.dropPeer(fromPeerId);
        const pc = new RTCPeerConnection(RTC_CONFIG);
        this.pcs.set(fromPeerId, pc);
        this.setupPcEvents(pc, fromPeerId);
        pc.ondatachannel = (e) => {
          this.setupDataChannel(e.channel, fromPeerId);
        };

        await pc.setRemoteDescription(new RTCSessionDescription(sdpObj));
        await this.flushPendingIce(fromPeerId, pc);
        this.allowSendingAudio(pc);

        const liveTrack = this.localStream && this.localStream.getAudioTracks()[0];
        if (liveTrack && this.localStream) {
          await this.sendAudioTrack(pc, liveTrack, this.localStream);
        }

        const answer = await pc.createAnswer();
        await pc.setLocalDescription(answer);
        if (window.AndroidWtRtc) {
          window.AndroidWtRtc.sendSignal(
            'signal:answer',
            fromPeerId,
            JSON.stringify({ type: answer.type, sdp: answer.sdp })
          );
        }
      } catch (e) {}
    }

    async handleAnswer(fromPeerId, sdpObj) {
      try {
        const pc = this.pcs.get(fromPeerId);
        if (pc && pc.signalingState !== 'stable') {
          await pc.setRemoteDescription(new RTCSessionDescription(sdpObj));
          await this.flushPendingIce(fromPeerId, pc);
        }
      } catch (e) {}
    }

    async handleIce(fromPeerId, candObj) {
      try {
        const pc = this.pcs.get(fromPeerId);
        if (!pc || !pc.remoteDescription) {
          const list = this.pendingIce.get(fromPeerId) || [];
          list.push(candObj);
          this.pendingIce.set(fromPeerId, list);
          return;
        }
        await pc.addIceCandidate(new RTCIceCandidate(candObj));
      } catch (e) {}
    }

    async flushPendingIce(peerId, pc) {
      const q = this.pendingIce.get(peerId);
      if (!q || q.length === 0) return;
      this.pendingIce.delete(peerId);
      for (const cand of q) {
        try { await pc.addIceCandidate(new RTCIceCandidate(cand)); } catch {}
      }
    }

    setupPcEvents(pc, targetPeerId) {
      pc.onicecandidate = (e) => {
        if (e.candidate && window.AndroidWtRtc) {
          window.AndroidWtRtc.sendSignal(
            'signal:ice',
            targetPeerId,
            JSON.stringify(e.candidate.toJSON ? e.candidate.toJSON() : e.candidate)
          );
        }
      };

      pc.ontrack = (e) => {
        const stream = (e.streams && e.streams[0]) || (e.track ? new MediaStream([e.track]) : null);
        if (!stream) return;
        let audioEl = this.audioEls.get(targetPeerId);
        if (!audioEl) {
          audioEl = document.createElement('audio');
          audioEl.autoplay = true;
          audioEl.setAttribute('playsinline', 'true');
          audioEl.style.display = 'none';
          document.body.appendChild(audioEl);
          this.audioEls.set(targetPeerId, audioEl);
        }
        audioEl.srcObject = stream;
        audioEl.muted = this.mutedPeers.has(targetPeerId);
        audioEl.play().catch(() => {});
      };

      pc.onconnectionstatechange = () => {
        const state = pc.connectionState;
        if (state === 'failed' || state === 'closed' || state === 'disconnected') {
          if (window.AndroidWtRtc) {
            window.AndroidWtRtc.onDataChannelState(targetPeerId, false);
          }
          if (state === 'failed' && !this.destroyed && this.peers.has(targetPeerId) && this.shouldInitiate(targetPeerId)) {
            setTimeout(() => {
              if (!this.destroyed && this.peers.has(targetPeerId) && pc === this.pcs.get(targetPeerId)) {
                void this.initiatePeer(targetPeerId);
              }
            }, 2000);
          }
        }
      };
    }

    setupDataChannel(dc, peerId) {
      this.dcs.set(peerId, dc);
      dc.onopen = () => {
        if (window.AndroidWtRtc) {
          window.AndroidWtRtc.onDataChannelState(peerId, true);
        }
      };
      dc.onclose = () => {
        this.dcs.delete(peerId);
        if (window.AndroidWtRtc) {
          window.AndroidWtRtc.onDataChannelState(peerId, false);
        }
      };
      dc.onmessage = (e) => {
        if (window.AndroidWtRtc && typeof e.data === 'string') {
          window.AndroidWtRtc.onDataChannelMessage(peerId, e.data);
        }
      };
    }

    broadcastData(rawJson) {
      for (const dc of this.dcs.values()) {
        if (dc.readyState === 'open') {
          try { dc.send(rawJson); } catch {}
        }
      }
    }

    async setMicEnabled(enable) {
      if (this.destroyed) return;
      if (!enable) {
        this.isMicActive = false;
        for (const pc of this.pcs.values()) {
          this.silencePcAudio(pc);
        }
        if (this.localStream) {
          this.localStream.getTracks().forEach(t => { try { t.stop(); } catch {} });
          this.localStream = null;
        }
        if (window.AndroidWtRtc) window.AndroidWtRtc.onMicState(false, null);
        return;
      }

      try {
        if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
          throw new Error('WebRTC mic unavailable in WebView');
        }
        if (!this.localStream || !this.localStream.active || this.localStream.getAudioTracks().length === 0) {
          this.localStream = await navigator.mediaDevices.getUserMedia({
            audio: {
              echoCancellation: true,
              noiseSuppression: true,
              autoGainControl: true,
            },
            video: false,
          });
        }
        const track = this.localStream.getAudioTracks()[0];
        if (!track) throw new Error('No microphone track available');
        track.enabled = true;
        for (const pc of this.pcs.values()) {
          await this.sendAudioTrack(pc, track, this.localStream);
        }
        this.isMicActive = true;
        this.unlockAudio();
        if (window.AndroidWtRtc) window.AndroidWtRtc.onMicState(true, null);
      } catch (err) {
        this.isMicActive = false;
        if (window.AndroidWtRtc) window.AndroidWtRtc.onMicState(false, String(err && err.message ? err.message : err));
      }
    }

    setPeerMuted(peerId, muted) {
      if (muted) this.mutedPeers.add(peerId);
      else this.mutedPeers.delete(peerId);
      const el = this.audioEls.get(peerId);
      if (el) el.muted = muted;
    }

    unlockAudio() {
      for (const el of this.audioEls.values()) {
        try { void el.play().catch(() => {}); } catch {}
      }
    }

    destroy() {
      this.destroyed = true;
      if (this.localStream) {
        this.localStream.getTracks().forEach(t => { try { t.stop(); } catch {} });
        this.localStream = null;
      }
      for (const key of Array.from(this.pcs.keys())) {
        this.dropPeer(key);
      }
    }
  }

  window.wtRtc = new WtWebRtcEngine();
})();
</script>
</body>
</html>
""".trimIndent()
