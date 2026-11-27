package com.nyyrox.aniverse.player

import org.json.JSONObject

/**
 * Self-contained responsive Web CinePlayer + All Zenkai LAN Providers Explorer HTML/CSS/JS bundle
 * served by [StreamProxyServer] at `/` and `/watch`.
 */
internal object LanCinePlayerHub {

    fun buildHtml(
        proxyBaseOrigin: String,
        stats: ProxyServerStats,
        nowPlayingJson: String
    ): String {
        val safeOrigin = htmlEscape(stats.lanUrl ?: proxyBaseOrigin)
        val reqCount = stats.requestCount

        return """<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover" />
  <title>Zenkai Web CinePlayer · LAN Hub</title>
  <style>
    :root {
      --bg: #07090f;
      --surface: #0e131e;
      --elev: #151c2c;
      --border: rgba(255,255,255,.09);
      --text: #f8fafc;
      --muted: #94a3b8;
      --accent: #ff2b3a;
      --green: #22c55e;
      --sky: #38bdf8;
    }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      background: radial-gradient(circle at top right, rgba(255,43,58,.08), transparent 40%), var(--bg);
      color: var(--text);
      -webkit-font-smoothing: antialiased;
    }
    .app { max-width: 1280px; margin: 0 auto; padding: 14px 16px 40px; }
    .topbar {
      display: flex; align-items: center; justify-content: space-between;
      gap: 12px; flex-wrap: wrap; margin-bottom: 14px;
    }
    .brand { display: flex; align-items: center; gap: 10px; }
    .brand-dot {
      width: 10px; height: 10px; border-radius: 50%;
      background: var(--green); box-shadow: 0 0 10px var(--green);
    }
    .brand-title { font-weight: 900; letter-spacing: .8px; font-size: 17px; }
    .brand-sub { font-size: 12px; color: var(--muted); font-family: ui-monospace, monospace; }
    .nav-tabs { display: flex; gap: 6px; background: var(--surface); padding: 4px; border-radius: 12px; border: 1px solid var(--border); }
    .tab-btn {
      border: 0; background: transparent; color: var(--muted); padding: 8px 14px;
      border-radius: 9px; font-weight: 700; font-size: 12.5px; cursor: pointer;
    }
    .tab-btn.active { background: var(--accent); color: #fff; }

    /* Web CinePlayer Stage */
    .player-shell {
      position: relative; width: 100%; aspect-ratio: 16/9; max-height: 76vh;
      background: #000; border-radius: 16px; overflow: hidden;
      border: 1px solid var(--border); box-shadow: 0 20px 50px rgba(0,0,0,.6);
      user-select: none;
    }
    .player-shell.fullscreen { max-height: none; border-radius: 0; border: 0; }
    video { width: 100%; height: 100%; object-fit: contain; display: block; background: #000; }
    iframe.embed-frame { width: 100%; height: 100%; border: 0; display: none; background: #000; }
    .player-shell.is-embed video { display: none; }
    .player-shell.is-embed iframe.embed-frame { display: block; }
    .player-shell.is-embed .cp-hud,
    .player-shell.is-embed .cp-subs { display: none !important; }

    /* Custom Subtitles Overlay */
    .cp-subs {
      position: absolute; left: 6%; right: 6%; bottom: 72px; text-align: center;
      pointer-events: none; z-index: 12; transition: bottom .2s ease;
    }
    .player-shell.idle .cp-subs { bottom: 26px; }
    .cp-sub-pill {
      display: inline-block; padding: 5px 12px; border-radius: 8px;
      background: rgba(0,0,0,.68); color: #fff; font-weight: 700;
      text-shadow: 0 1px 4px #000, 0 0 8px #000; line-height: 1.38;
      white-space: pre-wrap; max-width: 92%;
    }
    .cp-sub-pill:empty { display: none; }

    /* CinePlayer HUD */
    .cp-hud {
      position: absolute; inset: 0; z-index: 15;
      display: flex; flex-direction: column; justify-content: space-between;
      background: linear-gradient(180deg, rgba(0,0,0,.72) 0%, transparent 28%, transparent 62%, rgba(0,0,0,.85) 100%);
      opacity: 1; transition: opacity .22s ease;
    }
    .player-shell.idle .cp-hud { opacity: 0; pointer-events: none; }
    .cp-top {
      display: flex; align-items: center; justify-content: space-between;
      padding: 14px 16px; gap: 12px;
    }
    .cp-title-wrap { min-width: 0; }
    .cp-title { font-weight: 800; font-size: 15px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .cp-meta { font-size: 12px; color: #cbd5e1; margin-top: 2px; display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
    .spec-badge {
      font-size: 10.5px; font-weight: 800; padding: 2px 7px; border-radius: 999px;
      background: rgba(56,189,248,.18); color: var(--sky); border: 1px solid rgba(56,189,248,.35);
    }
    .cp-center {
      display: flex; align-items: center; justify-content: center; gap: 26px;
      flex: 1;
    }
    .cp-big-btn {
      width: 56px; height: 56px; border-radius: 50%; border: 1px solid rgba(255,255,255,.22);
      background: rgba(15,19,28,.65); backdrop-filter: blur(8px);
      color: #fff; font-size: 14px; font-weight: 800; cursor: pointer;
      display: grid; place-items: center;
    }
    .cp-play-btn {
      width: 68px; height: 68px; background: rgba(255,43,58,.92); border-color: rgba(255,255,255,.35);
      font-size: 20px;
    }
    .cp-bottom { padding: 8px 16px 14px; }
    .seek-wrap { display: flex; align-items: center; gap: 10px; margin-bottom: 8px; }
    .time-txt { font-size: 11.5px; font-variant-numeric: tabular-nums; color: #e2e8f0; min-width: 46px; }
    input[type="range"].seek {
      flex: 1; accent-color: var(--accent); cursor: pointer; height: 5px;
    }
    .ctrl-row { display: flex; align-items: center; justify-content: space-between; gap: 8px; flex-wrap: wrap; }
    .ctrl-group { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
    .cp-btn {
      border: 1px solid rgba(255,255,255,.14); background: rgba(20,25,38,.78);
      color: #f1f5f9; border-radius: 10px; padding: 6px 10px; font-size: 12px;
      font-weight: 700; cursor: pointer; display: inline-flex; align-items: center; gap: 5px;
    }
    .cp-btn.on { background: var(--accent); border-color: var(--accent); color: #fff; }
    .cp-select {
      border: 1px solid rgba(255,255,255,.16); background: rgba(15,19,28,.9);
      color: #fff; border-radius: 10px; padding: 6px 8px; font-size: 12px; font-weight: 600;
      max-width: 170px;
    }

    /* Status & Empty overlay inside stage */
    .stage-overlay {
      position: absolute; inset: 0; z-index: 10; display: none;
      align-items: center; justify-content: center; flex-direction: column; gap: 10px;
      background: rgba(7,9,15,.84); padding: 24px; text-align: center;
    }
    .stage-overlay.show { display: flex; }
    .spinner {
      width: 36px; height: 36px; border: 3px solid rgba(255,255,255,.15);
      border-top-color: var(--accent); border-radius: 50%; animation: spin .8s linear infinite;
    }
    @keyframes spin { to { transform: rotate(360deg); } }

    /* Popover Panels */
    .sub-bar {
      display: flex; align-items: center; justify-content: space-between; gap: 10px;
      flex-wrap: wrap; margin-top: 10px; padding: 10px 14px; border-radius: 14px;
      background: var(--surface); border: 1px solid var(--border);
    }
    .pill-row { display: flex; gap: 6px; flex-wrap: wrap; align-items: center; }

    /* Workspace Sections */
    .panel {
      margin-top: 14px; background: var(--surface); border: 1px solid var(--border);
      border-radius: 16px; padding: 16px;
    }
    .panel-title {
      font-size: 12px; font-weight: 800; letter-spacing: .8px; text-transform: uppercase;
      color: var(--muted); margin: 0 0 10px;
    }
    .search-row { display: flex; gap: 8px; margin-bottom: 14px; flex-wrap: wrap; }
    .search-input {
      flex: 1; min-width: 220px; background: var(--elev); color: var(--text);
      border: 1px solid var(--border); border-radius: 12px; padding: 10px 14px;
      font-size: 14px; outline: none;
    }
    .primary-btn {
      border: 0; background: var(--accent); color: #fff; border-radius: 12px;
      padding: 10px 18px; font-weight: 800; font-size: 13px; cursor: pointer;
    }
    .ghost-btn {
      border: 1px solid var(--border); background: var(--elev); color: var(--text);
      border-radius: 10px; padding: 8px 12px; font-weight: 700; font-size: 12px; cursor: pointer;
      text-decoration: none; display: inline-flex; align-items: center; gap: 6px;
    }

    /* Cards & Providers Grid */
    .media-grid {
      display: grid; grid-template-columns: repeat(auto-fill, minmax(132px, 1fr)); gap: 12px;
    }
    .media-card {
      background: var(--elev); border: 1px solid var(--border); border-radius: 12px;
      overflow: hidden; cursor: pointer; transition: transform .15s ease, border-color .15s ease;
    }
    .media-card:hover { transform: translateY(-2px); border-color: rgba(255,255,255,.35); }
    .media-card.active { border-color: var(--accent); box-shadow: 0 0 0 1px var(--accent); }
    .media-poster { width: 100%; aspect-ratio: 2/3; object-fit: cover; display: block; background: #0a0d14; }
    .media-info { padding: 8px; }
    .media-name { font-size: 12.5px; font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .media-sub { font-size: 11px; color: var(--muted); margin-top: 2px; }

    .srv-grid { display: flex; flex-wrap: wrap; gap: 8px; }
    .srv-chip {
      border: 1px solid var(--border); background: var(--elev); color: var(--text);
      border-radius: 12px; padding: 8px 12px; cursor: pointer; text-align: left;
    }
    .srv-chip.active { background: rgba(255,43,58,.2); border-color: var(--accent); }
    .srv-chip-name { font-size: 12.5px; font-weight: 800; }
    .srv-chip-tags { font-size: 10px; color: var(--muted); margin-top: 2px; }

    .ep-grid { display: flex; flex-wrap: wrap; gap: 6px; max-height: 150px; overflow-y: auto; }
    .ep-btn {
      min-width: 42px; padding: 7px 10px; border-radius: 9px; border: 1px solid var(--border);
      background: var(--elev); color: var(--text); font-weight: 700; font-size: 12px; cursor: pointer;
    }
    .ep-btn.active { background: #fff; color: #000; border-color: #fff; }
  </style>
</head>
<body>
<div class="app">
  <div class="topbar">
    <div class="brand">
      <div class="brand-dot"></div>
      <div>
        <div class="brand-title">ZENKAI WEB CINEPLAYER</div>
        <div class="brand-sub">$safeOrigin · LAN Bridge · $reqCount requests</div>
      </div>
    </div>
    <div class="nav-tabs">
      <button class="tab-btn active" id="tabNow" onclick="switchTab('now')">Now Playing</button>
      <button class="tab-btn" id="tabMovies" onclick="switchTab('movies')">Movies &amp; Series</button>
      <button class="tab-btn" id="tabAnime" onclick="switchTab('anime')">Anime</button>
    </div>
  </div>

  <!-- Web CinePlayer Stage -->
  <div class="player-shell" id="playerShell">
    <video id="vid" playsinline crossorigin="anonymous"></video>
    <iframe id="embedFrame" class="embed-frame" allowfullscreen allow="autoplay; fullscreen; encrypted-media"></iframe>

    <div class="cp-subs"><span class="cp-sub-pill" id="subText" style="font-size:18px;"></span></div>

    <div class="stage-overlay" id="stageOverlay">
      <div class="spinner" id="stageSpinner" style="display:none;"></div>
      <div id="stageMsg" style="font-weight:700;font-size:15px;">Ready · Pick a title below or sync from phone</div>
      <div class="pill-row" id="stageActions"></div>
    </div>

    <div class="cp-hud" id="cpHud">
      <div class="cp-top">
        <div class="cp-title-wrap">
          <div class="cp-title" id="cpTitle">Zenkai Web CinePlayer</div>
          <div class="cp-meta">
            <span id="cpSubtitle">LAN Cinema Bridge</span>
            <span class="spec-badge" id="cpSpec" style="display:none;">HD</span>
          </div>
        </div>
        <div class="ctrl-group">
          <button class="cp-btn" onclick="syncFromPhone()">Sync Phone</button>
          <button class="cp-btn" id="btnPrevEp" onclick="stepEpisode(-1)" style="display:none;">Prev Ep</button>
          <button class="cp-btn" id="btnNextEp" onclick="stepEpisode(1)" style="display:none;">Next Ep</button>
        </div>
      </div>

      <div class="cp-center" onclick="handleStageClick(event)">
        <button class="cp-big-btn" onclick="event.stopPropagation(); seekRel(-10)">-10s</button>
        <button class="cp-big-btn cp-play-btn" id="btnCenterPlay" onclick="event.stopPropagation(); togglePlay()">▶</button>
        <button class="cp-big-btn" onclick="event.stopPropagation(); seekRel(10)">+10s</button>
      </div>

      <div class="cp-bottom">
        <div class="seek-wrap">
          <span class="time-txt" id="lblCur">0:00</span>
          <input type="range" class="seek" id="seekBar" min="0" max="1000" value="0" />
          <span class="time-txt" id="lblDur" style="text-align:right;">0:00</span>
        </div>
        <div class="ctrl-row">
          <div class="ctrl-group">
            <button class="cp-btn" id="btnPlay" onclick="togglePlay()">Play</button>
            <button class="cp-btn" id="btnMute" onclick="toggleMute()">Audio On</button>
            <select class="cp-select" id="selSpeed" onchange="setSpeed(this.value)" title="Playback Speed">
              <option value="0.75">0.75x</option>
              <option value="1" selected>1.0x</option>
              <option value="1.25">1.25x</option>
              <option value="1.5">1.5x</option>
              <option value="2">2.0x</option>
            </select>
          </div>
          <div class="ctrl-group">
            <select class="cp-select" id="selQuality" onchange="onQualityPick(this.value)" title="Video Quality"></select>
            <select class="cp-select" id="selAudio" onchange="onAudioPick(this.value)" title="Audio / Dub Track"></select>
            <select class="cp-select" id="selSub" onchange="onSubtitlePick(this.value)" title="Captions"></select>
            <button class="cp-btn" id="btnCcToggle" onclick="toggleCaptions()">CC On</button>
            <button class="cp-btn" onclick="togglePip()">PiP</button>
            <button class="cp-btn" onclick="toggleFullscreen()">Full</button>
          </div>
        </div>
      </div>
    </div>
  </div>

  <!-- Quick Captions & Mirror Bar -->
  <div class="sub-bar">
    <div class="pill-row">
      <span style="font-size:12px;color:var(--muted);font-weight:700;">Captions:</span>
      <button class="ghost-btn" onclick="nudgeSubOffset(-0.5)">-0.5s</button>
      <span id="lblSubOffset" style="font-size:12px;font-weight:700;">0.0s</span>
      <button class="ghost-btn" onclick="nudgeSubOffset(0.5)">+0.5s</button>
      <select class="cp-select" id="selSubSize" onchange="setSubSize(this.value)">
        <option value="15">Sub Small</option>
        <option value="18" selected>Sub Medium</option>
        <option value="23">Sub Large</option>
      </select>
    </div>
    <div class="pill-row">
      <a class="ghost-btn" id="btnDirectLink" href="#" target="_blank" style="display:none;">Open / Download Stream</a>
      <button class="ghost-btn" id="btnEmbedFallback" onclick="forceEmbedFallback()" style="display:none;">Embed Fallback</button>
    </div>
  </div>

  <!-- Extraction & Dub Bar -->
  <div class="panel" id="extractorPanel" style="display:none;">
    <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:10px;">
      <div>
        <div class="panel-title" style="margin:0;" id="extractHeader">ZENKAI LAN PROVIDERS</div>
        <div id="extractStatus" style="font-size:12.5px;color:var(--muted);margin-top:3px;">Select a server to extract via phone</div>
      </div>
      <div class="pill-row" id="dubRow"></div>
    </div>
    <div id="tvPicker" style="display:none;margin-bottom:12px;">
      <div class="pill-row" id="seasonRow" style="margin-bottom:8px;"></div>
      <div class="ep-grid" id="epGrid"></div>
    </div>
    <div class="srv-grid" id="srvGrid"></div>
  </div>

  <!-- Search & Trending Catalog Panel -->
  <div class="panel" id="catalogPanel" style="display:none;">
    <div class="search-row">
      <input class="search-input" id="searchBox" placeholder="Search movies, series, or anime on LAN..." onkeydown="if(event.key==='Enter') runSearch()" />
      <button class="primary-btn" onclick="runSearch()">Search</button>
      <button class="ghost-btn" id="btnSubAudio" onclick="toggleAnimeAudioMode()" style="display:none;">Audio: SUB</button>
    </div>
    <div class="panel-title" id="catalogLabel">Trending</div>
    <div class="media-grid" id="mediaGrid"></div>
  </div>
</div>

<script src="https://cdn.jsdelivr.net/npm/hls.js@1.5.18/dist/hls.min.js"></script>
<script>
  var INITIAL_NOW_PLAYING = $nowPlayingJson;

  var state = {
    tab: 'now',
    hls: null,
    cues: [],
    ccEnabled: true,
    subOffset: 0,
    subsList: [],
    selectedSubUrl: '',
    streamsList: [],
    activeStreamUrl: '',
    embedUrl: '',
    audioTracks: [],
    dubsList: [],
    selectedDub: '',
    movieServers: [],
    animeServers: [],
    animeAudioMode: 'sub',
    media: null, // { kind: 'movie'|'tv'|'anime', id, title, poster, season, episode, imdbId, year, seasons: [] }
    serverId: 'moviebox',
    idleTimer: null
  };

  var vid = document.getElementById('vid');
  var shell = document.getElementById('playerShell');
  var embedFrame = document.getElementById('embedFrame');
  var stageOverlay = document.getElementById('stageOverlay');
  var stageSpinner = document.getElementById('stageSpinner');
  var stageMsg = document.getElementById('stageMsg');
  var stageActions = document.getElementById('stageActions');

  function escHtml(s) {
    return String(s || '').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
  }

  function showOverlay(loading, msg, actionsHtml) {
    stageSpinner.style.display = loading ? 'block' : 'none';
    stageMsg.textContent = msg || '';
    stageActions.innerHTML = actionsHtml || '';
    stageOverlay.classList.add('show');
  }
  function hideOverlay() { stageOverlay.classList.remove('show'); }

  function bumpHud() {
    shell.classList.remove('idle');
    clearTimeout(state.idleTimer);
    if (!vid.paused) {
      state.idleTimer = setTimeout(function() { shell.classList.add('idle'); }, 3200);
    }
  }
  shell.addEventListener('mousemove', bumpHud);
  shell.addEventListener('touchstart', bumpHud, { passive: true });

  function handleStageClick() {
    if (shell.classList.contains('idle')) { bumpHud(); }
    else { togglePlay(); }
  }

  function togglePlay() {
    if (vid.paused) vid.play().catch(function(){});
    else vid.pause();
    bumpHud();
  }
  function toggleMute() {
    vid.muted = !vid.muted;
    document.getElementById('btnMute').textContent = vid.muted ? 'Muted' : 'Audio On';
    document.getElementById('btnMute').classList.toggle('on', vid.muted);
  }
  function seekRel(sec) {
    if (!isNaN(vid.duration)) {
      vid.currentTime = Math.max(0, Math.min(vid.duration, vid.currentTime + sec));
    }
    bumpHud();
  }
  function setSpeed(val) { vid.playbackRate = parseFloat(val) || 1; }
  function togglePip() {
    if (document.pictureInPictureElement) document.exitPictureInPicture().catch(function(){});
    else if (vid.requestPictureInPicture) vid.requestPictureInPicture().catch(function(){});
  }
  function toggleFullscreen() {
    if (!document.fullscreenElement) (shell.requestFullscreen || shell.webkitRequestFullscreen).call(shell);
    else (document.exitFullscreen || document.webkitExitFullscreen).call(document);
  }
  document.addEventListener('fullscreenchange', function() {
    shell.classList.toggle('fullscreen', !!document.fullscreenElement);
  });

  document.addEventListener('keydown', function(e) {
    if (document.activeElement && document.activeElement.tagName === 'INPUT') return;
    if (e.key === ' ' || e.key.toLowerCase() === 'k') { e.preventDefault(); togglePlay(); }
    else if (e.key === 'ArrowLeft' || e.key.toLowerCase() === 'j') seekRel(-10);
    else if (e.key === 'ArrowRight' || e.key.toLowerCase() === 'l') seekRel(10);
    else if (e.key.toLowerCase() === 'f') toggleFullscreen();
    else if (e.key.toLowerCase() === 'c') toggleCaptions();
    else if (e.key.toLowerCase() === 'm') toggleMute();
  });

  function fmtTime(sec) {
    if (!isFinite(sec) || sec < 0) return '0:00';
    sec = Math.floor(sec);
    var h = Math.floor(sec / 3600), m = Math.floor((sec % 3600) / 60), s = sec % 60;
    var mm = h > 0 && m < 10 ? '0' + m : '' + m;
    var ss = s < 10 ? '0' + s : '' + s;
    return h > 0 ? (h + ':' + mm + ':' + ss) : (mm + ':' + ss);
  }

  var seekBar = document.getElementById('seekBar');
  var isSeeking = false;
  seekBar.addEventListener('input', function() {
    isSeeking = true;
    if (isFinite(vid.duration) && vid.duration > 0) {
      document.getElementById('lblCur').textContent = fmtTime((seekBar.value / 1000) * vid.duration);
    }
  });
  seekBar.addEventListener('change', function() {
    if (isFinite(vid.duration) && vid.duration > 0) {
      vid.currentTime = (seekBar.value / 1000) * vid.duration;
    }
    isSeeking = false;
  });

  vid.addEventListener('play', function() {
    document.getElementById('btnPlay').textContent = 'Pause';
    document.getElementById('btnCenterPlay').textContent = '❚❚';
    bumpHud();
  });
  vid.addEventListener('pause', function() {
    document.getElementById('btnPlay').textContent = 'Play';
    document.getElementById('btnCenterPlay').textContent = '▶';
    shell.classList.remove('idle');
  });
  vid.addEventListener('loadedmetadata', function() {
    document.getElementById('lblDur').textContent = fmtTime(vid.duration);
    hideOverlay();
  });
  vid.addEventListener('timeupdate', function() {
    if (!isSeeking && isFinite(vid.duration) && vid.duration > 0) {
      seekBar.value = Math.floor((vid.currentTime / vid.duration) * 1000);
      document.getElementById('lblCur').textContent = fmtTime(vid.currentTime);
    }
    renderActiveCue();
  });
  vid.addEventListener('error', function() {
    var html = '';
    if (state.embedUrl) {
      html += '<button class="primary-btn" onclick="forceEmbedFallback()">Open Embed Player</button>';
    }
    if (state.media) {
      html += '<button class="ghost-btn" onclick="tryNextServer()">Try Next Provider</button>';
    }
    showOverlay(false, 'Playback error on this mirror. Switch quality or provider.', html);
  });

  /* ── WebVTT & SRT Cue Parser + Renderer ── */
  function parseTimestamp(str) {
    var clean = str.trim().replace(',', '.');
    var p = clean.split(':');
    if (p.length === 3) return parseFloat(p[0]) * 3600 + parseFloat(p[1]) * 60 + parseFloat(p[2]);
    if (p.length === 2) return parseFloat(p[0]) * 60 + parseFloat(p[1]);
    return 0;
  }
  function parseSubtitleCues(rawText) {
    var out = [];
    var blocks = String(rawText || '').replace(/^\uFEFF/, '').replace(/\r\n/g, '\n').replace(/\r/g, '\n').split(/\n\n+/);
    for (var i = 0; i < blocks.length; i++) {
      var lines = blocks[i].split('\n').map(function(l){ return l.trim(); }).filter(Boolean);
      if (!lines.length) continue;
      var tsIdx = -1;
      for (var j = 0; j < lines.length; j++) {
        if (lines[j].indexOf('-->') !== -1) { tsIdx = j; break; }
      }
      if (tsIdx === -1) continue;
      var tsParts = lines[tsIdx].split('-->');
      var st = parseTimestamp(tsParts[0]);
      var en = parseTimestamp((tsParts[1] || '').trim().split(/\s+/)[0]);
      var txt = lines.slice(tsIdx + 1).join('\n')
        .replace(/\{\\an\d+\}/gi, '')
        .replace(/<[^>]+>/g, '');
      if (en > st && txt.trim()) out.push({ start: st, end: en, text: txt.trim() });
    }
    return out;
  }
  function renderActiveCue() {
    var pill = document.getElementById('subText');
    if (!state.ccEnabled || !state.cues.length) { pill.textContent = ''; return; }
    var t = (vid.currentTime || 0) - state.subOffset;
    var active = [];
    for (var i = 0; i < state.cues.length; i++) {
      var c = state.cues[i];
      if (t >= c.start && t <= c.end) active.push(c.text);
    }
    pill.textContent = active.join('\n');
  }
  function toggleCaptions() {
    state.ccEnabled = !state.ccEnabled;
    document.getElementById('btnCcToggle').textContent = state.ccEnabled ? 'CC On' : 'CC Off';
    document.getElementById('btnCcToggle').classList.toggle('on', state.ccEnabled);
    renderActiveCue();
  }
  function nudgeSubOffset(delta) {
    state.subOffset = Math.round((state.subOffset + delta) * 10) / 10;
    document.getElementById('lblSubOffset').textContent = state.subOffset.toFixed(1) + 's';
    renderActiveCue();
  }
  function setSubSize(px) { document.getElementById('subText').style.fontSize = px + 'px'; }

  function populateSubtitles(subs) {
    state.subsList = subs || [];
    var sel = document.getElementById('selSub');
    sel.innerHTML = '<option value="">CC: Off</option>';
    var autoPick = '';
    for (var i = 0; i < state.subsList.length; i++) {
      var s = state.subsList[i];
      var u = s.proxiedVttUrl || s.url || '';
      if (!u) continue;
      var lbl = (s.label || s.lang || s.language || 'Subtitle') + (s.source ? ' (' + s.source + ')' : '');
      var opt = document.createElement('option');
      opt.value = u;
      opt.textContent = lbl;
      sel.appendChild(opt);
      if (!autoPick && /english/i.test(lbl)) autoPick = u;
    }
    if (!autoPick && state.subsList.length) autoPick = state.subsList[0].proxiedVttUrl || state.subsList[0].url || '';
    if (autoPick) {
      sel.value = autoPick;
      onSubtitlePick(autoPick);
    } else {
      state.cues = [];
      renderActiveCue();
    }
  }
  function onSubtitlePick(url) {
    state.selectedSubUrl = url || '';
    if (!url) {
      state.ccEnabled = false;
      state.cues = [];
      document.getElementById('btnCcToggle').textContent = 'CC Off';
      document.getElementById('btnCcToggle').classList.remove('on');
      renderActiveCue();
      return;
    }
    state.ccEnabled = true;
    document.getElementById('btnCcToggle').textContent = 'CC On';
    document.getElementById('btnCcToggle').classList.add('on');
    fetch(url).then(function(r){ return r.text(); }).then(function(txt) {
      if (state.selectedSubUrl === url) {
        state.cues = parseSubtitleCues(txt);
        renderActiveCue();
      }
    }).catch(function(){ state.cues = []; });
  }

  /* ── Stream Loader (HLS Multi-Audio + Quality Switch + Resume) ── */
  function destroyHls() {
    if (state.hls) {
      try { state.hls.destroy(); } catch (e) {}
      state.hls = null;
    }
  }
  function loadVideoUrl(url, resumeAtSec, formatHint) {
    shell.classList.remove('is-embed');
    embedFrame.src = 'about:blank';
    state.activeStreamUrl = url;
    state.activeFormatHint = formatHint || '';
    var dl = document.getElementById('btnDirectLink');
    dl.href = url;
    dl.style.display = url ? 'inline-flex' : 'none';
    showOverlay(true, 'Buffering stream via LAN bridge...', '');
    destroyHls();

    var isHls = (formatHint === 'hls' || url.indexOf('.m3u8') !== -1 || url.indexOf('is_hls=1') !== -1) && url.indexOf('/local?') === -1;
    if (isHls && window.Hls && Hls.isSupported()) {
      var h = new Hls({ enableWorker: true, startPosition: resumeAtSec > 2 ? resumeAtSec : -1 });
      state.hls = h;
      h.on(Hls.Events.MANIFEST_PARSED, function(_e, d) {
        populateHlsLevels(h.levels || []);
        populateHlsAudio(h.audioTracks || []);
        vid.play().catch(function(){});
      });
      h.on(Hls.Events.AUDIO_TRACKS_UPDATED, function(_e, d) {
        populateHlsAudio(d.audioTracks || []);
      });
      h.on(Hls.Events.ERROR, function(_e, d) {
        if (d.fatal) {
          if (d.type === Hls.ErrorTypes.NETWORK_ERROR) h.startLoad();
          else if (d.type === Hls.ErrorTypes.MEDIA_ERROR) h.recoverMediaError();
          else {
            var html = state.embedUrl ? '<button class="primary-btn" onclick="forceEmbedFallback()">Open Embed Player</button>' : '';
            showOverlay(false, 'HLS playback failed on this browser.', html);
          }
        }
      });
      h.loadSource(url);
      h.attachMedia(vid);
    } else {
      populateHlsAudio([]);
      vid.src = url;
      if (resumeAtSec > 2) {
        vid.addEventListener('loadedmetadata', function restoreSeek() {
          vid.removeEventListener('loadedmetadata', restoreSeek);
          try { vid.currentTime = resumeAtSec; } catch (e) {}
        });
      }
      vid.play().catch(function(){});
    }
  }

  function forceEmbedFallback() {
    if (!state.embedUrl) return;
    destroyHls();
    try { vid.pause(); vid.removeAttribute('src'); vid.load(); } catch (e) {}
    hideOverlay();
    shell.classList.add('is-embed');
    embedFrame.src = state.embedUrl;
  }

  function populateQualitySelect(streams, activeUrl) {
    state.streamsList = streams || [];
    var sel = document.getElementById('selQuality');
    sel.innerHTML = '';
    if (!state.streamsList.length) {
      sel.innerHTML = '<option value="">Auto</option>';
      return;
    }
    for (var i = 0; i < state.streamsList.length; i++) {
      var s = state.streamsList[i];
      var u = s.proxiedUrl || s.url || '';
      var opt = document.createElement('option');
      opt.value = 'stream:' + i;
      opt.textContent = (s.quality || 'HD') + (s.sizeLabel ? ' · ' + s.sizeLabel : '');
      if (u && activeUrl && u === activeUrl) opt.selected = true;
      sel.appendChild(opt);
    }
  }
  function populateHlsLevels(levels) {
    if (!levels || levels.length <= 1 || state.streamsList.length > 1) return;
    var sel = document.getElementById('selQuality');
    sel.innerHTML = '<option value="hls:-1">Auto (ABR)</option>';
    for (var i = 0; i < levels.length; i++) {
      var l = levels[i];
      var opt = document.createElement('option');
      opt.value = 'hls:' + i;
      opt.textContent = (l.height ? l.height + 'p' : ('Level ' + (i + 1)));
      sel.appendChild(opt);
    }
  }
  function onQualityPick(val) {
    if (!val) return;
    if (val.indexOf('hls:') === 0 && state.hls) {
      state.hls.currentLevel = parseInt(val.slice(4), 10);
      return;
    }
    if (val.indexOf('stream:') === 0) {
      var idx = parseInt(val.slice(7), 10);
      var item = state.streamsList[idx];
      if (item) {
        var u = item.proxiedUrl || item.url;
        var pos = vid.currentTime || 0;
        document.getElementById('cpSpec').textContent = (item.quality || '') + (item.specTag ? ' · ' + item.specTag : '');
        document.getElementById('cpSpec').style.display = 'inline-block';
        loadVideoUrl(u, pos, item.format || '');
      }
    }
  }

  function populateHlsAudio(tracks) {
    state.audioTracks = tracks || [];
    var sel = document.getElementById('selAudio');
    if (state.hls && state.audioTracks.length) {
      sel.innerHTML = '';
      for (var i = 0; i < state.audioTracks.length; i++) {
        var t = state.audioTracks[i];
        var opt = document.createElement('option');
        opt.value = 'hls:' + i;
        opt.textContent = 'Audio: ' + (t.name || t.lang || ('Track ' + (i + 1)));
        if (state.hls.audioTrack === i) opt.selected = true;
        sel.appendChild(opt);
      }
      return;
    }
    if (state.dubsList && state.dubsList.length) {
      sel.innerHTML = '';
      for (var j = 0; j < state.dubsList.length; j++) {
        var d = state.dubsList[j];
        var dOpt = document.createElement('option');
        dOpt.value = 'dub:' + d.id;
        dOpt.textContent = 'Dub: ' + d.label;
        if (d.selected || d.id === state.selectedDub) dOpt.selected = true;
        sel.appendChild(dOpt);
      }
      return;
    }
    sel.innerHTML = '<option value="">Default Audio</option>';
  }
  function onAudioPick(val) {
    if (!val) return;
    if (val.indexOf('hls:') === 0 && state.hls) {
      state.hls.audioTrack = parseInt(val.slice(4), 10);
    } else if (val.indexOf('dub:') === 0 && state.media) {
      state.selectedDub = val.slice(4);
      extractCurrentMedia();
    }
  }

  function applyNowPlaying(np) {
    if (!np || !np.streamUrl) {
      showOverlay(false, 'Start playing on your phone or pick a Movie / Anime below.', '');
      return;
    }
    document.getElementById('cpTitle').textContent = np.title || 'Zenkai Web CinePlayer';
    document.getElementById('cpSubtitle').textContent = np.episodeTitle || 'Playing on Phone · LAN Sync';
    state.embedUrl = '';
    document.getElementById('btnEmbedFallback').style.display = 'none';
    populateQualitySelect(np.streams || [], np.streamUrl);
    populateSubtitles(np.subtitles && np.subtitles.length ? np.subtitles : (np.subtitleUrl ? [{ label: 'Subtitles', proxiedVttUrl: np.subtitleUrl, url: np.subtitleUrl }] : []));
    loadVideoUrl(np.streamUrl, 0, np.isHls ? 'hls' : '');
  }

  function syncFromPhone() {
    fetch('/status').then(function(r){ return r.json(); }).then(function(d) {
      if (d && d.nowPlaying) applyNowPlaying(d.nowPlaying);
      else showOverlay(false, 'Nothing is playing on phone right now. Browse Movies or Anime below.', '');
    }).catch(function(){});
  }

  /* ── Tabs & Catalog Browser ── */
  function switchTab(tab) {
    state.tab = tab;
    document.getElementById('tabNow').classList.toggle('active', tab === 'now');
    document.getElementById('tabMovies').classList.toggle('active', tab === 'movies');
    document.getElementById('tabAnime').classList.toggle('active', tab === 'anime');
    document.getElementById('catalogPanel').style.display = tab === 'now' ? 'none' : 'block';
    document.getElementById('btnSubAudio').style.display = tab === 'anime' ? 'inline-flex' : 'none';
    if (tab === 'movies') {
      document.getElementById('extractorPanel').style.display = state.media && state.media.kind !== 'anime' ? 'block' : 'none';
      if (!document.getElementById('searchBox').value.trim()) loadTrendingMovies();
    } else if (tab === 'anime') {
      document.getElementById('extractorPanel').style.display = state.media && state.media.kind === 'anime' ? 'block' : 'none';
      if (!document.getElementById('searchBox').value.trim()) loadTrendingAnime();
    } else {
      document.getElementById('extractorPanel').style.display = state.media ? 'block' : 'none';
      syncFromPhone();
    }
  }

  function loadTrendingMovies() {
    document.getElementById('catalogLabel').textContent = 'Trending Movies & Series';
    fetch('/api/movies/trending?type=all').then(function(r){ return r.json(); }).then(function(d){
      renderCatalogCards(d.items || [], 'tmdb');
    }).catch(function(){});
  }
  function loadTrendingAnime() {
    document.getElementById('catalogLabel').textContent = 'Trending Anime';
    fetch('/api/anime/search?q=').then(function(r){ return r.json(); }).then(function(d){
      renderCatalogCards(d.items || [], 'anime');
    }).catch(function(){});
  }
  function runSearch() {
    var q = document.getElementById('searchBox').value.trim();
    if (state.tab === 'anime') {
      document.getElementById('catalogLabel').textContent = q ? ('Anime Results: ' + q) : 'Trending Anime';
      fetch('/api/anime/search?q=' + encodeURIComponent(q)).then(function(r){ return r.json(); }).then(function(d){
        renderCatalogCards(d.items || [], 'anime');
      });
    } else {
      if (state.tab === 'now') switchTab('movies');
      document.getElementById('catalogLabel').textContent = q ? ('Movie & TV Results: ' + q) : 'Trending';
      var ep = q ? ('/api/movies/search?q=' + encodeURIComponent(q)) : '/api/movies/trending?type=all';
      fetch(ep).then(function(r){ return r.json(); }).then(function(d){
        renderCatalogCards(d.items || [], 'tmdb');
      });
    }
  }

  function renderCatalogCards(items, mode) {
    var grid = document.getElementById('mediaGrid');
    grid.innerHTML = '';
    for (var i = 0; i < items.length; i++) {
      (function(item) {
        var card = document.createElement('div');
        card.className = 'media-card';
        card.innerHTML = '<img class="media-poster" loading="lazy" src="' + escHtml(item.poster || '') + '" />' +
          '<div class="media-info"><div class="media-name">' + escHtml(item.title) + '</div>' +
          '<div class="media-sub">' + escHtml((item.type || (mode === 'anime' ? 'ANIME' : 'MOVIE')).toUpperCase()) + (item.year ? ' · ' + item.year : '') + '</div></div>';
        card.onclick = function() {
          if (mode === 'anime') selectAnime(item.id, item.title);
          else selectMovieOrTv(item.type || 'movie', item.id, item.title, item.year);
        };
        grid.appendChild(card);
      })(items[i]);
    }
  }

  function selectMovieOrTv(type, id, title, year) {
    state.media = { kind: type === 'tv' ? 'tv' : 'movie', id: id, title: title, year: year || '', season: 1, episode: 1, imdbId: '', seasons: [] };
    state.selectedDub = '';
    document.getElementById('extractorPanel').style.display = 'block';
    document.getElementById('extractHeader').textContent = title + ' · Zenkai LAN Providers';
    fetch('/api/movies/details?type=' + encodeURIComponent(type) + '&id=' + id)
      .then(function(r){ return r.json(); })
      .then(function(d) {
        if (state.media && state.media.id === id) {
          state.media.imdbId = d.imdbId || '';
          state.media.year = d.year || state.media.year;
          state.media.seasons = d.seasons || [];
          renderTvPicker();
          loadMovieServersAndExtract();
        }
      }).catch(function() {
        loadMovieServersAndExtract();
      });
  }

  function loadMovieServersAndExtract() {
    var m = state.media;
    fetch('/api/movies/servers?id=' + m.id + '&type=' + m.kind + '&season=' + m.season + '&episode=' + m.episode)
      .then(function(r){ return r.json(); })
      .then(function(d) {
        state.movieServers = d.servers || [];
        if (!state.movieServers.some(function(s){ return s.id === state.serverId; }) && state.movieServers.length) {
          state.serverId = state.movieServers[0].id;
        }
        renderServersGrid(state.movieServers);
        extractCurrentMedia();
      });
  }

  function renderTvPicker() {
    var box = document.getElementById('tvPicker');
    var m = state.media;
    if (!m || m.kind === 'movie') {
      box.style.display = 'none';
      document.getElementById('btnPrevEp').style.display = 'none';
      document.getElementById('btnNextEp').style.display = 'none';
      return;
    }
    box.style.display = 'block';
    document.getElementById('btnPrevEp').style.display = m.episode > 1 ? 'inline-flex' : 'none';
    document.getElementById('btnNextEp').style.display = 'inline-flex';
    var sRow = document.getElementById('seasonRow');
    var eGrid = document.getElementById('epGrid');
    sRow.innerHTML = '';
    eGrid.innerHTML = '';

    var totalEps = 24;
    if (m.kind === 'tv' && m.seasons && m.seasons.length) {
      for (var i = 0; i < m.seasons.length; i++) {
        (function(s) {
          if (s.seasonNumber <= 0) return;
          var btn = document.createElement('button');
          btn.className = 'ep-btn' + (m.season === s.seasonNumber ? ' active' : '');
          btn.textContent = 'Season ' + s.seasonNumber;
          btn.onclick = function() { m.season = s.seasonNumber; m.episode = 1; renderTvPicker(); extractCurrentMedia(); };
          sRow.appendChild(btn);
          if (m.season === s.seasonNumber) totalEps = Math.max(1, s.episodeCount || 12);
        })(m.seasons[i]);
      }
    } else if (m.kind === 'anime') {
      totalEps = Math.max(1, m.episodes || 12);
    }

    for (var ep = 1; ep <= Math.min(totalEps, 100); ep++) {
      (function(n) {
        var b = document.createElement('button');
        b.className = 'ep-btn' + (m.episode === n ? ' active' : '');
        b.textContent = 'E' + n;
        b.onclick = function() { m.episode = n; renderTvPicker(); extractCurrentMedia(); };
        eGrid.appendChild(b);
      })(ep);
    }
  }

  function stepEpisode(delta) {
    if (!state.media || state.media.kind === 'movie') return;
    var next = state.media.episode + delta;
    if (next < 1) return;
    state.media.episode = next;
    renderTvPicker();
    extractCurrentMedia();
  }

  function selectAnime(id, title) {
    state.media = { kind: 'anime', id: id, title: title, season: 1, episode: 1, episodes: 12 };
    document.getElementById('extractorPanel').style.display = 'block';
    document.getElementById('extractHeader').textContent = title + ' · Anime LAN Extractors';
    fetch('/api/anime/details?id=' + id).then(function(r){ return r.json(); }).then(function(d) {
      if (state.media && state.media.id === id) {
        state.media.episodes = d.episodes || 12;
        renderTvPicker();
      }
    }).catch(function(){});
    fetch('/api/anime/servers?id=' + id + '&ep=1&audio=' + state.animeAudioMode)
      .then(function(r){ return r.json(); })
      .then(function(d) {
        state.animeServers = d.servers || [];
        if (state.animeServers.length) state.serverId = state.animeServers[0].id;
        renderServersGrid(state.animeServers);
        extractCurrentMedia();
      });
  }

  function toggleAnimeAudioMode() {
    state.animeAudioMode = state.animeAudioMode === 'sub' ? 'dub' : (state.animeAudioMode === 'dub' ? 'multi' : 'sub');
    document.getElementById('btnSubAudio').textContent = 'Audio: ' + state.animeAudioMode.toUpperCase();
    if (state.media && state.media.kind === 'anime') {
      fetch('/api/anime/servers?id=' + state.media.id + '&ep=' + state.media.episode + '&audio=' + state.animeAudioMode)
        .then(function(r){ return r.json(); })
        .then(function(d) {
          state.animeServers = d.servers || [];
          renderServersGrid(state.animeServers);
          extractCurrentMedia();
        });
    }
  }

  function renderServersGrid(servers) {
    var grid = document.getElementById('srvGrid');
    grid.innerHTML = '';
    for (var i = 0; i < servers.length; i++) {
      (function(s) {
        var btn = document.createElement('button');
        btn.className = 'srv-chip' + (s.id === state.serverId ? ' active' : '');
        var tags = (s.tags || []).slice(0, 3).join(' · ') || (s.isDirect ? 'Direct' : 'Embed / Sniff');
        btn.innerHTML = '<div class="srv-chip-name">' + escHtml(s.name || s.label) + '</div><div class="srv-chip-tags">' + escHtml(tags) + '</div>';
        btn.onclick = function() { state.serverId = s.id; renderServersGrid(servers); extractCurrentMedia(); };
        grid.appendChild(btn);
      })(servers[i]);
    }
  }

  function tryNextServer() {
    var list = state.media && state.media.kind === 'anime' ? state.animeServers : state.movieServers;
    if (!list.length) return;
    var idx = -1;
    for (var i = 0; i < list.length; i++) if (list[i].id === state.serverId) { idx = i; break; }
    var next = list[(idx + 1) % list.length];
    if (next) { state.serverId = next.id; renderServersGrid(list); extractCurrentMedia(); }
  }

  function extractCurrentMedia() {
    var m = state.media;
    if (!m) return;
    document.getElementById('cpTitle').textContent = m.title;
    document.getElementById('cpSubtitle').textContent = (m.kind === 'movie' ? 'Movie' : (m.kind === 'anime' ? 'Episode ' + m.episode : 'S' + m.season + ' E' + m.episode)) + ' · ' + state.serverId;
    document.getElementById('extractStatus').textContent = 'Extracting via ' + state.serverId + '...';
    showOverlay(true, 'Extracting ' + m.title + ' on phone (' + state.serverId + ')...', '');

    if (m.kind === 'anime') {
      var aUrl = '/api/anime/stream?id=' + m.id + '&ep=' + m.episode + '&server=' + encodeURIComponent(state.serverId) + '&audio=' + encodeURIComponent(state.animeAudioMode);
      fetch(aUrl).then(function(r){ return r.json(); }).then(handleExtractResponse).catch(function() {
        showOverlay(false, 'Anime extraction error on ' + state.serverId, '<button class="ghost-btn" onclick="tryNextServer()">Try Next Provider</button>');
      });
    } else {
      var mUrl = '/api/movies/stream?tmdbId=' + m.id + '&type=' + m.kind + '&season=' + m.season + '&episode=' + m.episode +
        '&server=' + encodeURIComponent(state.serverId) + '&title=' + encodeURIComponent(m.title) +
        (m.imdbId ? '&imdbId=' + encodeURIComponent(m.imdbId) : '') +
        (m.year ? '&year=' + encodeURIComponent(m.year) : '') +
        (state.selectedDub ? '&dub=' + encodeURIComponent(state.selectedDub) : '');
      fetch(mUrl).then(function(r){ return r.json(); }).then(handleExtractResponse).catch(function() {
        showOverlay(false, 'Movie extraction error on ' + state.serverId, '<button class="ghost-btn" onclick="tryNextServer()">Try Next Provider</button>');
      });
    }
  }

  function handleExtractResponse(res) {
    state.embedUrl = (res && res.embedUrl) || '';
    document.getElementById('btnEmbedFallback').style.display = state.embedUrl ? 'inline-flex' : 'none';
    state.dubsList = (res && res.dubs) || [];

    var dubRow = document.getElementById('dubRow');
    dubRow.innerHTML = '';
    if (state.dubsList.length) {
      for (var i = 0; i < state.dubsList.length; i++) {
        (function(d) {
          var b = document.createElement('button');
          b.className = 'ghost-btn';
          if (d.selected || d.id === state.selectedDub) b.style.borderColor = 'var(--accent)';
          b.textContent = d.label;
          b.onclick = function() { state.selectedDub = d.id; extractCurrentMedia(); };
          dubRow.appendChild(b);
        })(state.dubsList[i]);
      }
    }

    if (res && res.success && (res.proxiedUrl || (res.streams && res.streams.length))) {
      var list = res.streams && res.streams.length ? res.streams : [{ quality: res.quality || 'HD', proxiedUrl: res.proxiedUrl, format: res.format || 'mp4' }];
      var mainUrl = res.proxiedUrl || list[0].proxiedUrl || list[0].url;
      document.getElementById('extractStatus').textContent = 'Ready · ' + list.length + ' stream(s), ' + ((res.subtitles || []).length) + ' caption track(s)';
      var specEl = document.getElementById('cpSpec');
      specEl.textContent = (res.quality || 'HD') + (list[0].specTag ? ' · ' + list[0].specTag : '');
      specEl.style.display = 'inline-block';
      populateQualitySelect(list, mainUrl);
      populateHlsAudio([]);
      populateSubtitles(res.subtitles || []);
      loadVideoUrl(mainUrl, 0, list[0].format || res.format || '');
    } else if (state.embedUrl) {
      document.getElementById('extractStatus').textContent = 'Direct stream unavailable — loaded Embed Fallback';
      populateSubtitles((res && res.subtitles) || []);
      forceEmbedFallback();
    } else {
      document.getElementById('extractStatus').textContent = (res && res.error) || 'No stream found on this provider';
      showOverlay(false, (res && res.error) || 'No stream found on ' + state.serverId, '<button class="ghost-btn" onclick="tryNextServer()">Try Next Provider</button>');
    }
  }

  // Boot: load phone Now Playing OR show trending shelf
  if (INITIAL_NOW_PLAYING && INITIAL_NOW_PLAYING.streamUrl) {
    applyNowPlaying(INITIAL_NOW_PLAYING);
  } else {
    switchTab('movies');
  }
</script>
</body>
</html>"""
    }

    private fun htmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
