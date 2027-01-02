package com.nyyrox.aniverse.player

/**
 * Self-contained Web CinePlayer (aligned 1:1 with Zenkai Web CinePlayer.tsx & cineplayer.css)
 * + redesigned sleek Obsidian LAN Hub & All Zenkai Providers Browser.
 *
 * Served by [StreamProxyServer] at `/` and `/watch` across all LAN devices using relative origins
 * (`window.location.origin`), full `hls.js` + native HLS fallback, custom VTT/SRT cue styling,
 * Caption Settings (Presets/Font/Color/Box/Sync), Picture/Video shaders, and live switching
 * across ALL available Movie/TV/Anime/Stremio/QuickJS servers.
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
  <title>Zenkai CinePlayer · LAN Hub</title>
  <style>
    :root {
      --bg: #08080a;
      --surface: rgba(16, 16, 20, 0.92);
      --elev: rgba(24, 24, 30, 0.96);
      --border: rgba(255, 255, 255, 0.11);
      --text: #fafafa;
      --muted: #9a9aa6;
      --a: #e50914;
      --a2: #ff4d6a;
      --green: #34d399;
    }
    * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
    body {
      margin: 0;
      font-family: Inter, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      background:
        radial-gradient(900px 420px at 88% -8%, rgba(229, 9, 20, 0.12), transparent 60%),
        radial-gradient(700px 360px at 10% 0%, rgba(255, 255, 255, 0.04), transparent 55%),
        var(--bg);
      color: var(--text);
      -webkit-font-smoothing: antialiased;
    }
    button, input, select { font-family: inherit; color: inherit; }
    .app { max-width: 1380px; margin: 0 auto; padding: 20px 22px 64px; }

    /* Sleek Monochrome-Crimson LAN Topbar */
    .topbar {
      display: flex; align-items: center; justify-content: space-between;
      gap: 14px; flex-wrap: wrap; margin-bottom: 18px;
      padding: 14px 18px; border-radius: 16px;
      background: rgba(14, 14, 18, 0.84);
      backdrop-filter: blur(20px); -webkit-backdrop-filter: blur(20px);
      border: 1px solid var(--border);
    }
    .brand { display: flex; align-items: center; gap: 10px; min-width: 0; }
    .brand-dot {
      width: 9px; height: 9px; border-radius: 50%; flex: none;
      background: var(--green); box-shadow: 0 0 10px var(--green);
    }
    .brand-title { font-weight: 800; letter-spacing: 0.6px; font-size: 14.5px; }
    .brand-sub { font-size: 11px; color: var(--muted); font-family: ui-monospace, monospace; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .nav-tabs { display: flex; gap: 6px; background: rgba(255,255,255,.04); padding: 4px; border-radius: 12px; border: 1px solid rgba(255,255,255,.08); }
    .tab-btn {
      border: 0; background: transparent; color: var(--muted); padding: 8px 16px;
      border-radius: 9px; font-weight: 700; font-size: 12.5px; cursor: pointer; transition: background .15s, color .15s;
    }
    .tab-btn:hover { color: #fff; }
    .tab-btn.active { background: #fff; color: #09090b; }

    /* Exact CinePlayer.tsx (.zp) Stage */
    .zp {
      position: relative; width: 100%; aspect-ratio: 16 / 9; max-height: 78vh;
      background: #000; border-radius: 18px; overflow: hidden;
      border: 1px solid var(--border); box-shadow: 0 28px 72px rgba(0,0,0,.78);
      container-type: size; isolation: isolate; color: #fff; user-select: none;
      --u: clamp(8px, min(2.4cqw, 4.2cqh), 14px);
      --tap: clamp(32px, min(6.6cqw, 12cqh), 40px);
      --bar: 92px;
    }
    .zp.zp-fs { max-height: none; border-radius: 0; border: 0; width: 100vw; height: 100dvh; }
    .zp-v {
      position: absolute; inset: 0; width: 100%; height: 100%;
      object-fit: contain; background: #000; transition: transform .18s ease;
    }
    iframe.zp-embed { position: absolute; inset: 0; width: 100%; height: 100%; border: 0; display: none; background: #000; z-index: 8; }
    .zp.is-embed .zp-v { display: none; }
    .zp.is-embed iframe.zp-embed { display: block; }
    .zp.is-embed .zp-ui, .zp.is-embed .zp-sub { display: none !important; }

    .zp-g { position: absolute; inset: 0; z-index: 5; touch-action: manipulation; }
    .zp:not(.show) .zp-g { cursor: none; }

    /* Scrim + HUD Layers */
    .zp-sc {
      position: absolute; inset: 0; z-index: 9; pointer-events: none;
      opacity: 0; transition: opacity .3s;
      background: linear-gradient(rgba(0,0,0,.62), transparent 28%), linear-gradient(to top, rgba(0,0,0,.84), transparent 38%);
    }
    .zp.show .zp-sc { opacity: 1; }
    .zp-ui {
      position: absolute; inset: 0; z-index: 20; pointer-events: none;
      display: flex; flex-direction: column; justify-content: space-between;
    }
    .zp-top, .zp-bot, .zp-mid {
      opacity: 0; transition: opacity .25s ease, transform .3s cubic-bezier(.2,.8,.2,1);
    }
    .zp.show .zp-top, .zp.show .zp-bot, .zp.show .zp-mid { opacity: 1; transform: none; }
    .zp.show .zp-ui button, .zp.show .zp-seek, .zp.show .zp-vol, .zp.show .zp-vg { pointer-events: auto; }

    /* Top Bar */
    .zp-top {
      position: relative; z-index: 2;
      display: flex; align-items: flex-start; gap: 14px;
      padding: 18px 20px 0; transform: translateY(-10px);
    }
    .zp-ti { flex: 1; min-width: 0; }
    .zp-ti h3 {
      margin: 0; font-size: clamp(14px, 1.4vw, 18px); font-weight: 700;
      white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
    }
    .zp-ti p {
      margin: 4px 0 0; font-size: 12.5px; font-weight: 500; opacity: 0.82;
      display: flex; align-items: center; gap: 8px; flex-wrap: wrap;
    }
    .zp-spec {
      font-size: 10.5px; font-weight: 700; padding: 2px 8px; border-radius: 6px;
      background: rgba(255,255,255,.14); border: 1px solid rgba(255,255,255,.18); color: #fff;
    }
    .zp-ac { display: flex; gap: 8px; flex: none; align-items: center; flex-wrap: wrap; }

    /* CinePlayer minimal flat buttons & pills */
    .zp-b {
      all: unset; box-sizing: border-box; position: relative; display: inline-grid; place-items: center; flex: none;
      width: var(--tap); height: var(--tap); border-radius: 9px; cursor: pointer;
      color: #fff; opacity: .94; transition: opacity .15s, background .15s, transform .15s;
    }
    .zp-b:hover { background: rgba(255,255,255,.14); opacity: 1; }
    .zp-b:active { transform: scale(.92); }
    .zp-b:disabled { opacity: .32; pointer-events: none; }
    .zp-b svg { width: 19px; height: 19px; grid-area: 1/1; }
    .zp-b.on { color: var(--a); }
    .zp-b.pill {
      width: auto; height: 36px; min-height: 36px; padding: 0 13px; gap: 7px;
      grid-auto-flow: column; border-radius: 9px; font-size: 12.5px; font-weight: 600;
      background: rgba(18,18,24,.72); border: 1px solid rgba(255,255,255,.14); backdrop-filter: blur(8px);
    }
    .zp-b.pill:hover { background: rgba(255,255,255,.18); }
    .zp-b.pill svg { width: 15px; height: 15px; }
    .zp-b em {
      font-style: normal; font-size: 10px; padding: 2px 6px; border-radius: 5px;
      background: var(--a); color: #fff; font-weight: 700;
    }
    .zp-t { font-size: 11px; font-weight: 800; letter-spacing: .02em; }

    /* Center Controls */
    .zp-mid {
      position: absolute; inset: 0; display: flex; align-items: center; justify-content: center;
      gap: clamp(18px, 3.6vw, 34px); pointer-events: none;
    }
    .zp-sd { width: 48px; height: 48px; border-radius: 50%; }
    .zp-sd svg { width: 22px; height: 22px; }
    .zp-n { grid-area: 1/1; font-size: 10px; font-weight: 800; margin-top: 2px; }
    .zp-hero {
      width: clamp(58px, 7.8vw, 74px); height: clamp(58px, 7.8vw, 74px);
      border-radius: 50%; background: rgba(0,0,0,.64); border: 1px solid rgba(255,255,255,.2);
      opacity: 1; position: relative;
    }
    .zp-hero:hover { background: rgba(229, 9, 20, 0.88); border-color: rgba(255,255,255,.35); }
    .zp-hero svg { width: 44%; height: 44%; }
    .zp-pn { width: 42px; height: 42px; border-radius: 50%; }

    /* Bottom Bar + Seek */
    .zp-bot {
      position: relative; z-index: 2;
      padding: 0 20px 14px; transform: translateY(10px);
    }
    .zp-sr { display: flex; align-items: center; gap: 12px; }
    .zp-tm { min-width: 3.4em; font-size: 12px; font-weight: 600; font-variant-numeric: tabular-nums; }
    .zp-tm.r { text-align: right; opacity: .78; }
    .zp-seek {
      position: relative; flex: 1; height: 24px; display: flex; align-items: center;
      cursor: pointer; touch-action: none;
    }
    .zp-tr { position: relative; width: 100%; height: 4px; border-radius: 99px; background: rgba(255,255,255,.22); transition: height .15s; }
    .zp-seek:hover .zp-tr, .zp-seek.drag .zp-tr { height: 6px; }
    .zp-bf, .zp-pl { position: absolute; left: 0; top: 0; bottom: 0; border-radius: inherit; }
    .zp-bf { background: rgba(255,255,255,.3); }
    .zp-pl { background: var(--a); }
    .zp-th {
      position: absolute; top: 50%; width: 13px; height: 13px; border-radius: 50%;
      background: var(--a); transform: translate(-50%, -50%) scale(0); transition: transform .15s;
    }
    .zp-seek:hover .zp-th, .zp-seek.drag .zp-th { transform: translate(-50%, -50%) scale(1.1); }
    .zp-tip {
      position: absolute; bottom: calc(100% + 6px); left: var(--x, 50%); transform: translateX(-50%);
      padding: 3px 8px; border-radius: 6px; font-size: 11px; font-weight: 600; font-variant-numeric: tabular-nums;
      background: rgba(14,14,18,.94); border: 1px solid rgba(255,255,255,.14); pointer-events: none;
      opacity: 0; transition: opacity .1s; white-space: nowrap;
    }
    .zp-tip.on { opacity: 1; }

    .zp-cr { display: flex; align-items: center; gap: 8px; margin-top: 6px; flex-wrap: wrap; }
    .zp-flex { flex: 1; }
    .zp-vg { display: flex; align-items: center; gap: 6px; }
    .zp-vol {
      -webkit-appearance: none; appearance: none; width: 0; height: 4px; border-radius: 99px;
      opacity: 0; cursor: pointer; outline: none; transition: width .22s ease, opacity .18s;
      background: linear-gradient(90deg, #fff var(--p, 100%), rgba(255,255,255,.25) var(--p, 100%));
    }
    .zp-vg:hover .zp-vol, .zp-vg:focus-within .zp-vol { width: 72px; opacity: 1; }
    .zp-vol::-webkit-slider-thumb { -webkit-appearance: none; width: 12px; height: 12px; border-radius: 50%; background: #fff; }
    @media (pointer: coarse) { .zp-vol { display: none !important; } }

    /* Subtitles Overlay */
    .zp-sub {
      position: absolute; left: 6%; right: 6%; bottom: 26px; z-index: 14;
      display: flex; justify-content: center; pointer-events: none;
      transition: bottom .25s cubic-bezier(.2,.8,.2,1);
    }
    .zp.show .zp-sub { bottom: 92px; }
    .zp-sub span {
      max-width: 94%; text-align: center; white-space: pre-line;
      font-weight: 700; line-height: 1.35; padding: .24em .7em; border-radius: .45em;
    }
    .zp-sub span:empty { display: none; }

    /* Feedback / Spinner / Error */
    .zp-spn {
      position: absolute; left: 50%; top: 50%; z-index: 16; width: 46px; height: 46px; margin: -23px 0 0 -23px;
      border-radius: 50%; border: 2.5px solid rgba(255,255,255,.2); border-top-color: #fff;
      border-right-color: var(--a); animation: zpspin .75s linear infinite; display: none;
    }
    .zp-spn.on { display: block; }
    @keyframes zpspin { to { transform: rotate(360deg); } }
    .zp-fb {
      position: absolute; top: 0; bottom: 0; width: 34%; z-index: 12; display: none;
      flex-direction: column; align-items: center; justify-content: center; gap: 4px;
      font-size: 13px; font-weight: 800; pointer-events: none;
    }
    .zp-fb.on { display: flex; }
    .zp-fb.l { left: 0; border-radius: 0 50% 50% 0; background: rgba(255,255,255,.12); }
    .zp-fb.r { right: 0; border-radius: 50% 0 0 50%; background: rgba(255,255,255,.12); }
    .zp-hold {
      position: absolute; top: 18px; left: 50%; transform: translateX(-50%); z-index: 25;
      padding: 4px 12px; border-radius: 99px; background: rgba(0,0,0,.72); border: 1px solid rgba(255,255,255,.16);
      font-size: 12px; font-weight: 700; display: none; align-items: center; gap: 6px;
    }
    .zp-hold.on { display: flex; }
    .zp-toast {
      position: absolute; z-index: 38; left: 50%; top: 56px; transform: translateX(-50%);
      padding: 6px 14px; border-radius: 99px; font-size: 12px; font-weight: 600;
      background: rgba(16,16,22,.88); backdrop-filter: blur(16px); border: 1px solid rgba(255,255,255,.14);
      pointer-events: none; display: none;
    }
    .zp-toast.on { display: block; }
    .zp-aud-warn {
      position: absolute; z-index: 34; left: 50%; top: 58px; transform: translateX(-50%);
      display: none; align-items: center; gap: 8px; flex-wrap: wrap; justify-content: center;
      max-width: min(92%, 520px); padding: 7px 12px; border-radius: 999px;
      background: rgba(20, 12, 16, 0.92); backdrop-filter: blur(16px);
      border: 1px solid rgba(251, 113, 133, 0.45); color: #fecdd3; font-size: 11.5px; font-weight: 600;
      box-shadow: 0 12px 32px rgba(0,0,0,.6);
    }
    .zp-aud-warn.on { display: flex; }
    .zp-aud-warn button {
      border: 1px solid rgba(255,255,255,.22); background: rgba(255,255,255,.12); color: #fff;
      border-radius: 999px; padding: 3px 9px; font-size: 11px; font-weight: 700; cursor: pointer;
    }
    .zp-b.warn { border-color: rgba(251,113,133,.5) !important; color: #fda4af !important; }
    .zp-badge.warn { border-color: rgba(251,113,133,.45); color: #fda4af; background: rgba(251,113,133,.14); }
    .zp-er {
      position: absolute; inset: 0; z-index: 40; display: none; flex-direction: column;
      align-items: center; justify-content: center; gap: 14px; text-align: center; padding: 24px;
      background: rgba(8,10,16,.9); backdrop-filter: blur(14px);
    }
    .zp-er.on { display: flex; }

    /* Frosted Glass Popups (exact CinePlayer.tsx .zp-pop match) */
    .zp-pop {
      position: absolute; z-index: 32; right: 20px; bottom: 98px;
      min-width: 248px; max-width: min(370px, 90vw); max-height: min(460px, 74cqh);
      overflow-y: auto; overscroll-behavior: contain; padding: 12px; border-radius: 14px;
      background: rgba(11, 11, 15, 0.94); backdrop-filter: blur(22px); -webkit-backdrop-filter: blur(22px);
      border: 1px solid rgba(255,255,255,.14); box-shadow: 0 20px 52px -8px rgba(0,0,0,.85);
      display: none; scrollbar-width: thin;
    }
    .zp-pop.on { display: block; }
    .zp-pop.top-pop { top: 64px; bottom: auto; right: 20px; }
    .zp-pop-cc { min-width: min(340px, 90vw); }
    .zp-ph {
      margin: 0; padding: 4px 10px 8px; font-size: 10.5px; font-weight: 700;
      letter-spacing: 0.08em; text-transform: uppercase; opacity: 0.62;
      display: flex; align-items: center; justify-content: space-between;
    }
    .zp-row {
      all: unset; box-sizing: border-box; width: 100%; min-height: 40px; padding: 8px 12px;
      border-radius: 10px; display: flex; align-items: center; justify-content: space-between; gap: 10px;
      cursor: pointer; font-size: 13px; font-weight: 500; color: rgba(255,255,255,.88);
      transition: background .15s, color .15s;
    }
    .zp-row:hover { background: rgba(255,255,255,.07); color: #fff; }
    .zp-row.on { background: rgba(255,255,255,.12); color: #fff; font-weight: 600; }
    .zp-row small { display: block; font-size: 10.5px; color: var(--muted); font-weight: 500; }
    .zp-chk { color: var(--a); font-weight: 800; font-size: 13px; flex: none; }
    .zp-badge { font-size: 9px; font-weight: 700; text-transform: uppercase; border: 1px solid rgba(255,255,255,.16); padding: 1px 5px; border-radius: 4px; color: #d4d4dc; }
    .zp-inp {
      width: 100%; height: 32px; border-radius: 9px; border: 1px solid rgba(255,255,255,.12);
      background: rgba(255,255,255,.06); padding: 0 10px; font-size: 12px; color: #fff; outline: none; margin-bottom: 6px;
    }
    .zp-sub-group { margin-left: 12px; padding-left: 8px; border-left: 1px solid rgba(255,255,255,.12); display: none; }
    .zp-sub-group.open { display: block; }

    /* Sheets Modal (.zp-sw / .zp-sh from CinePlayer.tsx) */
    .zp-sw {
      position: fixed; inset: 0; z-index: 200; display: none; align-items: center; justify-content: center;
      background: rgba(0,0,0,.58); backdrop-filter: blur(8px); padding: 14px;
    }
    .zp-sw.on { display: flex; }
    .zp-sh {
      width: min(100%, 460px); max-height: 82dvh; display: flex; flex-direction: column;
      background: rgba(18, 18, 24, 0.94); border: 1px solid rgba(255,255,255,.14);
      border-radius: 16px; box-shadow: 0 18px 48px rgba(0,0,0,.75); overflow: hidden;
    }
    .zp-sh-h {
      display: flex; align-items: center; justify-content: space-between;
      padding: 12px 14px; border-bottom: 1px solid rgba(255,255,255,.08);
    }
    .zp-sh-h h4 { margin: 0; font-size: 14px; font-weight: 700; }
    .zp-sh-b { overflow-y: auto; padding: 12px 14px 16px; display: flex; flex-direction: column; gap: 8px; }
    .zp-tabs { display: flex; gap: 6px; border-bottom: 1px solid rgba(255,255,255,.08); padding-bottom: 8px; margin-bottom: 4px; flex-wrap: wrap; }
    .zp-tab {
      border: 0; background: transparent; color: var(--muted); padding: 5px 10px;
      border-radius: 7px; font-size: 12px; font-weight: 700; cursor: pointer;
    }
    .zp-tab.on { background: rgba(255,255,255,.12); color: #fff; }
    .zp-pg { display: flex; flex-wrap: wrap; gap: 6px; }
    .zp-pi {
      border: 1px solid rgba(255,255,255,.1); background: rgba(255,255,255,.06); color: #fff;
      border-radius: 7px; padding: 6px 11px; font-size: 12px; font-weight: 600; cursor: pointer;
    }
    .zp-pi.on { background: var(--a); border-color: transparent; }
    .zp-sec { margin: 8px 0 3px; font-size: 10.5px; font-weight: 700; text-transform: uppercase; letter-spacing: .07em; color: var(--muted); }
    .zp-prev-box {
      padding: 12px; border-radius: 10px; background: #09090d; border: 1px solid rgba(255,255,255,.08);
      text-align: center; min-height: 52px; display: grid; place-items: center;
    }

    /* Quick Server Strip & Catalog UI (Sleek Monochrome Obsidian Card Design) */
    .panel {
      margin-top: 18px; background: var(--surface); border: 1px solid var(--border);
      border-radius: 16px; padding: 18px 20px;
    }
    .panel-head {
      display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; margin-bottom: 14px;
    }
    .panel-title { font-size: 11px; font-weight: 800; letter-spacing: 0.9px; text-transform: uppercase; color: var(--muted); }
    .srv-grid { display: flex; flex-wrap: wrap; gap: 10px; }
    .srv-chip {
      border: 1px solid rgba(255,255,255,.12); background: rgba(255,255,255,.04); color: var(--text);
      border-radius: 12px; padding: 9px 14px; cursor: pointer; text-align: left; transition: border-color .15s, background .15s;
    }
    .srv-chip:hover { border-color: rgba(255,255,255,.32); }
    .srv-chip.active { background: rgba(229,9,20,.16); border-color: var(--a); }
    .srv-chip-name { font-size: 12.5px; font-weight: 700; }
    .srv-chip-tags { font-size: 10.5px; color: var(--muted); margin-top: 3px; }

    .search-row { display: flex; gap: 10px; margin-bottom: 16px; flex-wrap: wrap; }
    .search-input {
      flex: 1; min-width: 220px; background: rgba(255,255,255,.05); color: #fff;
      border: 1px solid var(--border); border-radius: 12px; padding: 11px 16px; font-size: 13.5px; outline: none;
    }
    .primary-btn {
      border: 0; background: #fff; color: #09090b; border-radius: 12px;
      padding: 10px 18px; font-weight: 800; font-size: 12.5px; cursor: pointer;
    }
    .ghost-btn {
      border: 1px solid var(--border); background: rgba(255,255,255,.06); color: #fff;
      border-radius: 10px; padding: 8px 14px; font-weight: 600; font-size: 12px; cursor: pointer; text-decoration: none;
    }
    .media-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(154px, 1fr)); gap: 16px; }
    .media-card {
      background: rgba(255,255,255,.035); border: 1px solid rgba(255,255,255,.09);
      border-radius: 13px; overflow: hidden; cursor: pointer; transition: transform .15s, border-color .15s;
    }
    .media-card:hover { transform: translateY(-2px); border-color: rgba(255,255,255,.35); }
    .media-poster { width: 100%; aspect-ratio: 2 / 3; object-fit: cover; display: block; background: #0c0c10; }
    .media-info { padding: 10px 12px; }
    .media-name { font-size: 12.5px; font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .media-sub { font-size: 10.5px; color: var(--muted); margin-top: 2px; }
    .ep-grid { display: flex; flex-wrap: wrap; gap: 6px; max-height: 150px; overflow-y: auto; margin-top: 8px; }
    .ep-btn {
      min-width: 44px; padding: 6px 10px; border-radius: 8px; border: 1px solid rgba(255,255,255,.1);
      background: rgba(255,255,255,.04); color: #fff; font-weight: 700; font-size: 12px; cursor: pointer;
    }
    .ep-btn.active { background: #fff; color: #09090b; border-color: #fff; }
  </style>
</head>
<body>
<div class="app">
  <div class="topbar">
    <div class="brand">
      <div class="brand-dot"></div>
      <div style="min-width:0;">
        <div class="brand-title">ZENKAI CINEPLAYER · LAN HUB</div>
        <div class="brand-sub" id="lanOriginLbl">$safeOrigin · $reqCount served</div>
      </div>
    </div>
    <div class="nav-tabs">
      <button class="tab-btn active" id="tabNow" onclick="switchTab('now')">Now Playing</button>
      <button class="tab-btn" id="tabMovies" onclick="switchTab('movies')">Movies &amp; TV</button>
      <button class="tab-btn" id="tabAnime" onclick="switchTab('anime')">Anime</button>
    </div>
  </div>

  <!-- Exact CinePlayer.tsx Video Stage -->
  <div class="zp show" id="zpStage">
    <video id="vid" class="zp-v" playsinline></video>
    <iframe id="embedFrame" class="zp-embed" allowfullscreen allow="autoplay; fullscreen; encrypted-media"></iframe>

    <div class="zp-g" onclick="onSurfaceTap(event)" ondblclick="onSurfaceDblClick(event)"></div>
    <div class="zp-sc"></div>

    <div class="zp-fb l" id="fbLeft"><span>-10s</span></div>
    <div class="zp-fb r" id="fbRight"><span>+10s</span></div>
    <div class="zp-hold" id="holdPill">2x Speed</div>
    <div class="zp-toast" id="zpToast"></div>
    <div class="zp-aud-warn" id="audWarnBanner">
      <span id="audWarnText">Audio format unsupported in browser</span>
      <button onclick="openSheet('set','audio')">Audio</button>
      <button onclick="copyActiveDirectUrl()">Copy VLC Link</button>
      <button onclick="state.audioDismissed=true;document.getElementById('audWarnBanner').classList.remove('on')" style="padding:2px 7px;">×</button>
    </div>
    <div class="zp-spn" id="zpSpin"></div>

    <div class="zp-sub"><span id="subText" style="font-size:18px;background:rgba(8,8,10,0.65);color:#fff;"></span></div>

    <div class="zp-ui" id="zpUi">
      <div class="zp-top">
        <div class="zp-ti">
          <h3 id="cpTitle">Zenkai CinePlayer</h3>
          <p>
            <span id="cpSubtitle">Connect or browse a title below</span>
            <span class="zp-spec" id="cpSpec" style="display:none;">HD</span>
          </p>
        </div>
        <div class="zp-ac">
          <button class="zp-b pill" id="btnServers" onclick="togglePop('srv', event)" title="Switch Server">
            <span>Server</span>
            <em id="lblActiveServer">Auto</em>
          </button>
          <button class="zp-b pill" id="btnEpisodesTop" onclick="openSheet('eps')" style="display:none;">Episodes</button>
          <button class="zp-b pill" onclick="syncFromPhone()" title="Sync Phone Stream">Sync Phone</button>
          <button class="zp-b pill" id="btnReportInfo" onclick="openSheet('set', 'info')" title="Stream Info">Info</button>
        </div>
      </div>

      <div class="zp-mid">
        <button class="zp-b zp-pn" id="btnPrevEp" onclick="stepEpisode(-1)" style="display:none;" title="Prev Episode">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="19 20 9 12 19 4 19 20"/><line x1="5" y1="19" x2="5" y2="5"/></svg>
        </button>
        <button class="zp-b zp-sd" onclick="seekRel(-10)" title="Back 10s [J]">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8"/><path d="M3 3v5h5"/></svg>
          <span class="zp-n">10</span>
        </button>
        <button class="zp-b zp-hero" id="btnCenterPlay" onclick="togglePlay()" title="Play/Pause [Space]">
          <svg id="icCenterPlay" viewBox="0 0 24 24" fill="currentColor"><polygon points="6 4 20 12 6 20 6 4"/></svg>
        </button>
        <button class="zp-b zp-sd" onclick="seekRel(10)" title="Forward 10s [L]">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8"/><path d="M21 3v5h-5"/></svg>
          <span class="zp-n">10</span>
        </button>
        <button class="zp-b zp-pn" id="btnNextEp" onclick="stepEpisode(1)" style="display:none;" title="Next Episode">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 4 15 12 5 20 5 4"/><line x1="19" y1="5" x2="19" y2="19"/></svg>
        </button>
      </div>

      <div class="zp-bot">
        <div class="zp-sr">
          <span class="zp-tm" id="lblCur">0:00</span>
          <div class="zp-seek" id="seekWrap">
            <div class="zp-tr">
              <i class="zp-bf" id="seekBuf" style="width:0%"></i>
              <i class="zp-pl" id="seekFill" style="width:0%"></i>
              <i class="zp-th" id="seekThumb" style="left:0%"></i>
            </div>
            <div class="zp-tip" id="seekTip">0:00</div>
          </div>
          <span class="zp-tm r" id="lblDur">0:00</span>
        </div>

        <div class="zp-cr">
          <div class="zp-vg">
            <button class="zp-b" id="btnMute" onclick="toggleMute()" title="Mute [M]">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"/><path d="M15.54 8.46a5 5 0 0 1 0 7.07"/><path d="M19.07 4.93a10 10 0 0 1 0 14.14"/></svg>
            </button>
            <input class="zp-vol" id="volRange" type="range" min="0" max="1" step="0.02" value="1" oninput="setVolume(this.value)" aria-label="Volume" />
          </div>
          <span class="zp-flex"></span>
          <button class="zp-b pill" id="btnSpeed" onclick="togglePop('spd', event)">1x</button>
          <button class="zp-b pill" id="btnQuality" onclick="togglePop('q', event)" style="display:none;">Auto</button>
          <button class="zp-b pill" id="btnAudio" onclick="togglePop('aud', event)" style="display:none;">Audio</button>
          <button class="zp-b on" id="btnCc" onclick="togglePop('cc', event)" title="Subtitles [C]"><span class="zp-t">CC</span></button>
          <a class="zp-b" id="btnDirectLink" href="#" target="_blank" style="display:none;" title="Open / Download">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
          </a>
          <button class="zp-b" onclick="openSheet('set', 'video')" title="Settings">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
          </button>
          <button class="zp-b" onclick="togglePip()" title="Picture in Picture">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><rect x="12" y="13" width="7" height="5" rx="1" fill="currentColor"/></svg>
          </button>
          <button class="zp-b" onclick="toggleFullscreen()" title="Fullscreen [F]">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="15 3 21 3 21 9"/><polyline points="9 21 3 21 3 15"/><line x1="21" y1="3" x2="14" y2="10"/><line x1="3" y1="21" x2="10" y2="14"/></svg>
          </button>
        </div>
      </div>
    </div>

    <!-- Frosted Glass Popups (.zp-pop) -->
    <div class="zp-pop" id="popSpd"></div>
    <div class="zp-pop" id="popQual"></div>
    <div class="zp-pop" id="popAud"></div>
    <div class="zp-pop top-pop" id="popSrv"></div>
    <div class="zp-pop zp-pop-cc" id="popCc"></div>

    <!-- Error / Ready Overlay -->
    <div class="zp-er on" id="stageOverlay">
      <p id="stageMsg">Ready · Sync phone playback or pick a Movie / Anime below</p>
      <div class="zp-pg" id="stageActions"></div>
    </div>
  </div>

  <!-- All Available Servers Strip (Synced Live for Current Title) -->
  <div class="panel" id="extractorPanel" style="display:none;">
    <div class="panel-head">
      <div>
        <div class="panel-title" id="extractHeader">AVAILABLE SERVERS (ALL PROVIDERS)</div>
        <div id="extractStatus" style="font-size:12px;color:var(--muted);margin-top:3px;">Switch server anytime across all native, plugin &amp; embed providers</div>
      </div>
      <div class="zp-pg" id="dubRow"></div>
    </div>
    <div class="srv-grid" id="srvGrid"></div>
  </div>

  <!-- Search & Catalog Browser -->
  <div class="panel" id="catalogPanel" style="display:none;">
    <div class="search-row">
      <input class="search-input" id="searchBox" placeholder="Search movies, series, or anime on LAN..." onkeydown="if(event.key==='Enter') runSearch()" />
      <button class="primary-btn" onclick="runSearch()">Search</button>
      <button class="ghost-btn" id="btnSubAudio" onclick="toggleAnimeAudioMode()" style="display:none;">Audio: SUB</button>
    </div>
    <div class="panel-title" id="catalogLabel" style="margin-bottom:10px;">Trending</div>
    <div class="media-grid" id="mediaGrid"></div>
  </div>
</div>

<!-- Settings & Episodes Sheet Portal (.zp-sw / .zp-sh matching CinePlayer.tsx) -->
<div class="zp-sw" id="zpSheetWrap" onclick="closeSheet()">
  <div class="zp-sh" onclick="event.stopPropagation()">
    <div class="zp-sh-h">
      <h4 id="zpSheetTitle">Settings</h4>
      <button class="zp-b" style="width:28px;height:28px;" onclick="closeSheet()">X</button>
    </div>
    <div class="zp-sh-b" id="zpSheetBody"></div>
  </div>
</div>

<script>
  // Load hls.js cleanly with CDN fallback + native HLS support for browsers/Smart TVs
  (function loadHlsLib() {
    var cdns = [
      'https://cdn.jsdelivr.net/npm/hls.js@1.5.18/dist/hls.min.js',
      'https://unpkg.com/hls.js@1.5.18/dist/hls.min.js'
    ];
    function tryLoad(idx) {
      if (window.Hls || idx >= cdns.length) return;
      var s = document.createElement('script');
      s.src = cdns[idx];
      s.async = true;
      s.onerror = function() { tryLoad(idx + 1); };
      document.head.appendChild(s);
    }
    tryLoad(0);
  })();

  var INITIAL_NOW_PLAYING = $nowPlayingJson;

  var SPEEDS = [0.5, 0.75, 1, 1.25, 1.5, 1.75, 2];
  var CAP_PRESETS = [
    { name: 'Default', font: 'Inter, Arial, sans-serif', color: '#ffffff', bg: 'rgba(8,8,10,0.68)', shadow: '0 2px 4px #000' },
    { name: 'Netflix', font: 'Roboto, Arial, sans-serif', color: '#ffffff', bg: 'transparent', shadow: '0 2px 5px #000, 0 0 2px #000' },
    { name: 'Fansub', font: 'Roboto, Arial, sans-serif', color: '#ffe14d', bg: 'transparent', shadow: '-2px -2px 0 #000, 2px -2px 0 #000, -2px 2px 0 #000, 2px 2px 0 #000' },
    { name: 'Cinema', font: 'Georgia, serif', color: '#ffffff', bg: 'transparent', shadow: '-1px -1px 0 #000, 1px 1px 0 #000' },
    { name: 'Accessible', font: 'Arial, sans-serif', color: '#ffe14d', bg: 'rgba(0,0,0,0.9)', shadow: 'none' }
  ];

  var state = {
    tab: 'now',
    hls: null,
    cues: [],
    ccEnabled: true,
    subOffset: 0,
    subSizePx: 18,
    capPreset: 0,
    subSearch: '',
    expandedLang: '',
    subsList: [],
    selectedSubUrl: '',
    streamsList: [],
    hlsLevels: [],
    activeStreamUrl: '',
    embedUrl: '',
    audioTracks: [],
    audioMode: 'orig',
    audioUnsupported: false,
    audioUnsupportedReason: '',
    audioDismissed: false,
    audioCtx: null,
    audioGain: null,
    audioSrcNode: null,
    audioCheckTimer: null,
    dubsList: [],
    selectedDub: '',
    servers: [],
    animeAudioMode: 'sub',
    media: null, // { kind: 'movie'|'tv'|'anime', id, title, year, imdbId, season, episode, episodes, seasons: [] }
    serverId: 'moviebox',
    aspect: 'Fit',
    zoom: 100,
    flip: false,
    vfx: { preset: 'off', brightness: 100, contrast: 100, saturation: 100 },
    speed: 1,
    idleTimer: null,
    uiHover: false,
    activePop: null,
    sheetTab: 'video',
    streamSpecText: ''
  };

  var vid = document.getElementById('vid');
  var stage = document.getElementById('zpStage');
  var embedFrame = document.getElementById('embedFrame');
  var stageOverlay = document.getElementById('stageOverlay');
  var stageMsg = document.getElementById('stageMsg');
  var stageActions = document.getElementById('stageActions');
  var spin = document.getElementById('zpSpin');

  // Rewrite any stale or cross-interface IP in proxied URLs to the exact origin the browser reached
  function sameOriginUrl(u) {
    if (!u) return '';
    if (u.charAt(0) === '/') return window.location.origin + u;
    try {
      var parsed = new URL(u, window.location.href);
      if (parsed.pathname === '/proxy' || parsed.pathname === '/local' || parsed.pathname.indexOf('/api/') === 0) {
        return window.location.origin + parsed.pathname + parsed.search;
      }
    } catch (e) {}
    return u;
  }

  function escHtml(s) {
    return String(s || '')
      .replace(/&/g,'&amp;')
      .replace(/</g,'&lt;')
      .replace(/>/g,'&gt;')
      .replace(/"/g,'&quot;')
      .replace(/'/g,'&#39;');
  }

  function flashToast(msg) {
    var el = document.getElementById('zpToast');
    el.textContent = msg;
    el.classList.add('on');
    clearTimeout(flashToast._t);
    flashToast._t = setTimeout(function() { el.classList.remove('on'); }, 1800);
  }

  function setBusy(on, msg) {
    spin.classList.toggle('on', !!on);
    if (msg) {
      stageMsg.textContent = msg;
      stageOverlay.classList.add('on');
    } else if (!on && stageOverlay.classList.contains('on') && vid.src) {
      stageOverlay.classList.remove('on');
    }
  }

  function showError(msg, actionsHtml) {
    spin.classList.remove('on');
    stageMsg.textContent = msg || 'Unable to load stream';
    stageActions.innerHTML = actionsHtml || '';
    stageOverlay.classList.add('on');
  }

  function hideOverlay() {
    spin.classList.remove('on');
    stageOverlay.classList.remove('on');
  }

  function bumpHud() {
    stage.classList.add('show');
    clearTimeout(state.idleTimer);
    var sheetOpen = document.getElementById('zpSheetWrap').classList.contains('on');
    if (!vid.paused && !state.activePop && !state.uiHover && !sheetOpen) {
      state.idleTimer = setTimeout(function() {
        var stillClosed = !state.activePop && !state.uiHover && !document.getElementById('zpSheetWrap').classList.contains('on');
        if (!vid.paused && stillClosed) stage.classList.remove('show');
      }, 6500);
    }
  }
  stage.addEventListener('mousemove', bumpHud);
  stage.addEventListener('pointermove', bumpHud);
  stage.addEventListener('touchstart', bumpHud, { passive: true });
  var uiChromeEl = document.getElementById('zpUi');
  uiChromeEl.addEventListener('mouseenter', function() { state.uiHover = true; clearTimeout(state.idleTimer); });
  uiChromeEl.addEventListener('mouseleave', function() { state.uiHover = false; bumpHud(); });
  uiChromeEl.addEventListener('touchstart', function() { bumpHud(); }, { passive: true });

  var tapTimer = null;
  function onSurfaceTap(e) {
    if (state.activePop) { closePop(); return; }
    if (tapTimer) return;
    tapTimer = setTimeout(function() {
      tapTimer = null;
      if (stage.classList.contains('show')) {
        if (!vid.paused) stage.classList.remove('show');
        else togglePlay();
      } else {
        bumpHud();
      }
    }, 220);
  }
  function onSurfaceDblClick(e) {
    if (tapTimer) { clearTimeout(tapTimer); tapTimer = null; }
    var rect = stage.getBoundingClientRect();
    var leftSide = (e.clientX - rect.left) < rect.width * 0.5;
    seekRel(leftSide ? -10 : 10);
    var fb = document.getElementById(leftSide ? 'fbLeft' : 'fbRight');
    fb.classList.add('on');
    setTimeout(function() { fb.classList.remove('on'); }, 550);
  }

  function togglePlay() {
    if (vid.paused) vid.play().catch(function(){});
    else vid.pause();
    bumpHud();
  }
  function toggleMute() {
    vid.muted = !vid.muted;
    document.getElementById('btnMute').classList.toggle('on', vid.muted);
  }
  function setVolume(v) {
    var n = parseFloat(v);
    vid.volume = isNaN(n) ? 1 : n;
    vid.muted = n === 0;
    document.getElementById('volRange').style.setProperty('--p', Math.round((vid.muted ? 0 : vid.volume) * 100) + '%');
  }
  function seekRel(sec) {
    if (isFinite(vid.duration) && vid.duration > 0) {
      vid.currentTime = Math.max(0, Math.min(vid.duration, vid.currentTime + sec));
    }
    bumpHud();
  }
  function setRate(val) {
    state.speed = parseFloat(val) || 1;
    vid.playbackRate = state.speed;
    document.getElementById('btnSpeed').textContent = state.speed + 'x';
  }
  function togglePip() {
    if (document.pictureInPictureElement) document.exitPictureInPicture().catch(function(){});
    else if (vid.requestPictureInPicture) vid.requestPictureInPicture().catch(function(){});
  }
  function toggleFullscreen() {
    if (!document.fullscreenElement) (stage.requestFullscreen || stage.webkitRequestFullscreen).call(stage);
    else (document.exitFullscreen || document.webkitExitFullscreen).call(document);
  }
  document.addEventListener('fullscreenchange', function() {
    stage.classList.toggle('zp-fs', !!document.fullscreenElement);
  });

  document.addEventListener('keydown', function(e) {
    if (document.activeElement && (document.activeElement.tagName === 'INPUT' || document.activeElement.tagName === 'TEXTAREA')) return;
    if (e.key === ' ' || e.key.toLowerCase() === 'k') { e.preventDefault(); togglePlay(); }
    else if (e.key === 'ArrowLeft' || e.key.toLowerCase() === 'j') seekRel(-10);
    else if (e.key === 'ArrowRight' || e.key.toLowerCase() === 'l') seekRel(10);
    else if (e.key.toLowerCase() === 'f') toggleFullscreen();
    else if (e.key.toLowerCase() === 'c') { state.ccEnabled = !state.ccEnabled; renderActiveCue(); flashToast(state.ccEnabled ? 'Captions On' : 'Captions Off'); }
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

  // Interactive Scrub Bar (.zp-seek)
  var seekWrap = document.getElementById('seekWrap');
  var isDraggingSeek = false;
  function fracFromEvt(e) {
    var r = seekWrap.getBoundingClientRect();
    return Math.max(0, Math.min(1, ((e.clientX || (e.touches && e.touches[0].clientX) || 0) - r.left) / Math.max(1, r.width)));
  }
  seekWrap.addEventListener('pointerdown', function(e) {
    isDraggingSeek = true;
    seekWrap.classList.add('drag');
    var f = fracFromEvt(e);
    document.getElementById('seekFill').style.width = (f * 100) + '%';
    document.getElementById('seekThumb').style.left = (f * 100) + '%';
    if (isFinite(vid.duration)) document.getElementById('lblCur').textContent = fmtTime(f * vid.duration);
  });
  seekWrap.addEventListener('pointermove', function(e) {
    var f = fracFromEvt(e);
    var tip = document.getElementById('seekTip');
    if (isFinite(vid.duration) && vid.duration > 0) {
      tip.textContent = fmtTime(f * vid.duration);
      tip.style.setProperty('--x', (f * 100) + '%');
      tip.classList.add('on');
    }
    if (isDraggingSeek) {
      document.getElementById('seekFill').style.width = (f * 100) + '%';
      document.getElementById('seekThumb').style.left = (f * 100) + '%';
      if (isFinite(vid.duration)) document.getElementById('lblCur').textContent = fmtTime(f * vid.duration);
    }
  });
  seekWrap.addEventListener('pointerleave', function() {
    document.getElementById('seekTip').classList.remove('on');
  });
  seekWrap.addEventListener('pointerup', function(e) {
    if (!isDraggingSeek) return;
    isDraggingSeek = false;
    seekWrap.classList.remove('drag');
    var f = fracFromEvt(e);
    if (isFinite(vid.duration) && vid.duration > 0) vid.currentTime = f * vid.duration;
  });

  vid.addEventListener('play', function() {
    document.getElementById('icCenterPlay').innerHTML = '<rect x="6" y="4" width="4" height="16"/><rect x="14" y="4" width="4" height="16"/>';
    bumpHud();
  });
  vid.addEventListener('pause', function() {
    document.getElementById('icCenterPlay').innerHTML = '<polygon points="6 4 20 12 6 20 6 4"/>';
    stage.classList.add('show');
  });
  vid.addEventListener('waiting', function() { spin.classList.add('on'); });
  vid.addEventListener('playing', function() { hideOverlay(); });
  vid.addEventListener('loadedmetadata', function() {
    document.getElementById('lblDur').textContent = fmtTime(vid.duration);
    hideOverlay();
  });
  vid.addEventListener('progress', function() {
    if (isFinite(vid.duration) && vid.duration > 0 && vid.buffered.length) {
      var b = vid.buffered.end(vid.buffered.length - 1);
      document.getElementById('seekBuf').style.width = Math.min(100, (b / vid.duration) * 100) + '%';
    }
  });
  vid.addEventListener('timeupdate', function() {
    if (!isDraggingSeek && isFinite(vid.duration) && vid.duration > 0) {
      var p = (vid.currentTime / vid.duration) * 100;
      document.getElementById('seekFill').style.width = p + '%';
      document.getElementById('seekThumb').style.left = p + '%';
      document.getElementById('lblCur').textContent = fmtTime(vid.currentTime);
    }
    renderActiveCue();
  });
  vid.addEventListener('error', function() {
    var html = '';
    if (state.embedUrl) html += '<button class="primary-btn" onclick="forceEmbedFallback()">Open Embed Player</button>';
    if (state.servers.length > 1) html += '<button class="ghost-btn" onclick="tryNextServer()">Try Next Server</button>';
    showError('Could not load stream on this server. Switch mirror or server.', html);
  });

  /* ── Subtitles Parser & Renderer ── */
  function parseTimestamp(str) {
    var p = str.trim().replace(',', '.').split(':');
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
      for (var j = 0; j < lines.length; j++) if (lines[j].indexOf('-->') !== -1) { tsIdx = j; break; }
      if (tsIdx === -1) continue;
      var tsParts = lines[tsIdx].split('-->');
      var st = parseTimestamp(tsParts[0]), en = parseTimestamp((tsParts[1] || '').trim().split(/\s+/)[0]);
      var txt = lines.slice(tsIdx + 1).join('\n').replace(/\{\\an\d+\}/gi, '').replace(/<[^>]+>/g, '');
      if (en > st && txt.trim()) out.push({ start: st, end: en, text: txt.trim() });
    }
    return out;
  }
  function renderActiveCue() {
    var pill = document.getElementById('subText');
    if (!state.ccEnabled || !state.cues.length) { pill.textContent = ''; return; }
    var t = (vid.currentTime || 0) - state.subOffset;
    var active = [];
    for (var i = 0; i < state.cues.length; i++) if (t >= state.cues[i].start && t <= state.cues[i].end) active.push(state.cues[i].text);
    pill.textContent = active.join('\n');
  }
  function applyCaptionStyle() {
    var pill = document.getElementById('subText');
    var p = CAP_PRESETS[state.capPreset] || CAP_PRESETS[0];
    pill.style.fontFamily = p.font;
    pill.style.color = p.color;
    pill.style.background = p.bg;
    pill.style.textShadow = p.shadow;
    pill.style.fontSize = state.subSizePx + 'px';
  }
  function populateSubtitles(subs) {
    state.subsList = subs || [];
    var autoPick = '';
    for (var i = 0; i < state.subsList.length; i++) {
      var s = state.subsList[i];
      var u = sameOriginUrl(s.proxiedVttUrl || s.url || '');
      if (!u) continue;
      if (!autoPick && /english/i.test((s.label || '') + ' ' + (s.lang || ''))) autoPick = u;
    }
    if (!autoPick && state.subsList.length) autoPick = sameOriginUrl(state.subsList[0].proxiedVttUrl || state.subsList[0].url || '');
    if (autoPick) onSubtitlePick(autoPick);
    else { state.cues = []; renderActiveCue(); }
  }
  function onSubtitlePick(url) {
    var reqUrl = sameOriginUrl(url || '');
    state.selectedSubUrl = reqUrl;
    if (!reqUrl) {
      state.ccEnabled = false;
      state.cues = [];
      document.getElementById('btnCc').classList.remove('on');
      renderActiveCue();
      return;
    }
    state.ccEnabled = true;
    document.getElementById('btnCc').classList.add('on');
    fetch(reqUrl).then(function(r){ return r.text(); }).then(function(txt) {
      if (state.selectedSubUrl !== reqUrl || !state.ccEnabled) return;
      state.cues = parseSubtitleCues(txt);
      renderActiveCue();
    }).catch(function(){
      if (state.selectedSubUrl === reqUrl) state.cues = [];
    });
  }

  /* ── Video Stream Loader (hls.js + native HLS + MP4/MKV) ── */
  function applyVideoTransform() {
    var ar = state.aspect;
    vid.style.objectFit = ar === 'Fill' ? 'cover' : (ar === 'Stretch' ? 'fill' : 'contain');
    var tx = (state.flip ? 'scaleX(-1) ' : '') + 'scale(' + (state.zoom / 100) + ')';
    vid.style.transform = tx;
    var flt = '';
    if (state.vfx.preset === 'vibrant') flt = 'saturate(1.28) contrast(1.06)';
    else if (state.vfx.preset === 'cinema') flt = 'contrast(1.12) saturate(1.12) brightness(0.97)';
    else if (state.vfx.preset === 'sharp') flt = 'contrast(1.15)';
    else if (state.vfx.preset === 'warm') flt = 'sepia(0.18) saturate(1.08)';
    else flt = 'brightness(' + state.vfx.brightness + '%) contrast(' + state.vfx.contrast + '%) saturate(' + state.vfx.saturation + '%)';
    vid.style.filter = flt;
  }

  function isAudioCodecSupported(codecStr, labelHint) {
    var raw = String((codecStr || '') + ' ' + (labelHint || '')).toLowerCase();
    var hasMs = typeof window.MediaSource !== 'undefined' && typeof MediaSource.isTypeSupported === 'function';
    function canMime(mime) {
      try {
        if (hasMs && MediaSource.isTypeSupported(mime)) return true;
        var res = vid.canPlayType(mime);
        return res === 'probably' || res === 'maybe';
      } catch (e) { return false; }
    }
    if (/(ec-3|eac3|e-ac-3|dd\+|ddp)/.test(raw)) return canMime('audio/mp4; codecs="ec-3"');
    if (/(ac-3|\bac3\b|dolby digital(?! plus))/.test(raw)) return canMime('audio/mp4; codecs="ac-3"');
    if (/(\bdts\b|dtsc|dts-hd|dtsx)/.test(raw)) return canMime('audio/mp4; codecs="dtsc"');
    if (/(truehd|mlp\b|atmos)/.test(raw)) return canMime('audio/mp4; codecs="mlpa"');
    if (codecStr && String(codecStr).trim()) {
      return canMime('audio/mp4; codecs="' + String(codecStr).trim() + '"') || canMime('audio/webm; codecs="' + String(codecStr).trim() + '"');
    }
    return true;
  }

  function detectAudioSupportAndWarn(forceReason) {
    var unsupportedReason = forceReason || '';
    if (!unsupportedReason && state.hls && state.audioTracks.length && state.hls.audioTrack >= 0) {
      var actTr = state.audioTracks[state.hls.audioTrack];
      if (actTr && !isAudioCodecSupported(actTr.audioCodec, actTr.name)) {
        unsupportedReason = 'Selected HLS track (' + (actTr.audioCodec || actTr.name || 'surround') + ') is not supported by this browser';
      }
    }
    if (!unsupportedReason) {
      var activeHint = (state.streamSpecText || '') + ' ' + (state.activeStreamUrl || '');
      if (/(ec-3|eac3|e-ac-3|dd\+|ddp|ac-3|\bac3\b|\bdts\b|truehd|atmos)/i.test(activeHint) && !isAudioCodecSupported('', activeHint)) {
        unsupportedReason = 'Audio codec in this stream (E-AC-3 / AC-3 / DTS / TrueHD) is unsupported in browser';
      }
    }
    state.audioUnsupported = !!unsupportedReason;
    state.audioUnsupportedReason = unsupportedReason;
    var warnEl = document.getElementById('audWarnBanner');
    var warnTxt = document.getElementById('audWarnText');
    if (unsupportedReason && !state.audioDismissed) {
      warnTxt.textContent = unsupportedReason;
      warnEl.classList.add('on');
    } else {
      warnEl.classList.remove('on');
    }
    updateQualityAndAudioPills();
  }

  function startRuntimeAudioProbe() {
    clearTimeout(state.audioCheckTimer);
    state.audioCheckTimer = setTimeout(function() {
      if (!state.activeStreamUrl || vid.paused || vid.muted) return;
      var silentChrome = (typeof vid.webkitAudioDecodedByteCount === 'number' && vid.currentTime > 1.8 && vid.webkitAudioDecodedByteCount === 0);
      var noMozAudio = (typeof vid.mozHasAudio === 'boolean' && vid.mozHasAudio === false && vid.currentTime > 1.8);
      if (silentChrome || noMozAudio) {
        detectAudioSupportAndWarn('No playable audio decoded in browser (switch track or copy URL for VLC)');
      }
    }, 2600);
  }

  function copyActiveDirectUrl() {
    var target = state.activeStreamUrl || '';
    if (!target) { flashToast('No active stream URL'); return; }
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(target).then(function(){ flashToast('Stream URL copied for VLC / MX Player'); });
    } else {
      window.prompt('Copy Stream URL for VLC / MX Player:', target);
    }
  }

  function ensureAudioGraph() {
    if (state.audioSrcNode) return true;
    var AC = window.AudioContext || window.webkitAudioContext;
    if (!AC) return false;
    try {
      var ctx = new AC();
      var src = ctx.createMediaElementSource(vid);
      var gain = ctx.createGain();
      src.connect(gain);
      gain.connect(ctx.destination);
      state.audioCtx = ctx;
      state.audioSrcNode = src;
      state.audioGain = gain;
      return true;
    } catch (e) {
      return false;
    }
  }

  function setAudioMode(mode) {
    state.audioMode = mode || 'orig';
    if (mode !== 'orig') {
      if (!ensureAudioGraph()) {
        flashToast('Browser blocked Web Audio processing for this external mirror');
        updateQualityAndAudioPills();
        return;
      }
      if (state.audioCtx && state.audioCtx.state === 'suspended') {
        state.audioCtx.resume().catch(function(){});
      }
      var dest = state.audioCtx.destination;
      try {
        if (mode === 'mono') {
          dest.channelCountMode = 'explicit';
          dest.channelCount = 1;
          state.audioGain.gain.value = 1.2;
        } else if (mode === 'stereo') {
          dest.channelCountMode = 'explicit';
          dest.channelCount = Math.min(dest.maxChannelCount || 2, 2);
          state.audioGain.gain.value = 1.08;
        } else if (mode === 'boost') {
          dest.channelCountMode = 'explicit';
          dest.channelCount = Math.min(dest.maxChannelCount || 2, 2);
          state.audioGain.gain.value = 1.85;
        }
      } catch (e) {}
    } else if (state.audioCtx && state.audioGain) {
      try {
        state.audioCtx.destination.channelCount = Math.min(state.audioCtx.destination.maxChannelCount || 2, 6);
        state.audioGain.gain.value = 1.0;
      } catch (e) {}
    }
    var labels = { orig: 'Original Channels', stereo: 'Stereo 2.0 Downmix', boost: 'Voice Boost (+6dB)', mono: 'Mono 1.0' };
    flashToast('Audio: ' + (labels[state.audioMode] || mode));
    updateQualityAndAudioPills();
  }

  function getBrowserNativeAudioTracks() {
    try {
      return vid.audioTracks ? Array.prototype.slice.call(vid.audioTracks) : [];
    } catch (e) { return []; }
  }

  function selectNativeAudioTrack(idx) {
    var list = getBrowserNativeAudioTracks();
    for (var i = 0; i < list.length; i++) list[i].enabled = (i === idx);
    detectAudioSupportAndWarn('');
  }

  function destroyHls() {
    if (state.hls) { try { state.hls.destroy(); } catch (e) {} state.hls = null; }
  }
  function loadVideoUrl(rawUrl, resumeAtSec, formatHint) {
    var url = sameOriginUrl(rawUrl);
    stage.classList.remove('is-embed');
    embedFrame.src = 'about:blank';
    state.activeStreamUrl = url;
    state.audioUnsupported = false;
    state.audioUnsupportedReason = '';
    state.audioDismissed = false;
    clearTimeout(state.audioCheckTimer);
    document.getElementById('audWarnBanner').classList.remove('on');
    if (url.indexOf(window.location.origin) === 0 || url.charAt(0) === '/') {
      vid.crossOrigin = 'anonymous';
    } else {
      vid.removeAttribute('crossorigin');
    }
    var dl = document.getElementById('btnDirectLink');
    dl.href = url;
    dl.style.display = url ? 'inline-grid' : 'none';
    setBusy(true, 'Buffering via LAN bridge...');
    destroyHls();

    var isHls = (formatHint === 'hls' || url.indexOf('.m3u8') !== -1 || url.indexOf('is_hls=1') !== -1) && url.indexOf('/local?') === -1;
    if (isHls && window.Hls && Hls.isSupported()) {
      var h = new Hls({ enableWorker: true, startPosition: resumeAtSec > 2 ? resumeAtSec : -1 });
      state.hls = h;
      h.on(Hls.Events.MANIFEST_PARSED, function() {
        state.hlsLevels = h.levels || [];
        state.audioTracks = h.audioTracks || [];
        detectAudioSupportAndWarn('');
        updateQualityAndAudioPills();
        vid.play().catch(function(){});
      });
      h.on(Hls.Events.AUDIO_TRACKS_UPDATED, function(_e, d) {
        state.audioTracks = d.audioTracks || [];
        detectAudioSupportAndWarn('');
        updateQualityAndAudioPills();
      });
      h.on(Hls.Events.AUDIO_TRACK_SWITCHED, function() {
        detectAudioSupportAndWarn('');
      });
      h.on(Hls.Events.ERROR, function(_e, d) {
        if (d.fatal) {
          if (d.type === Hls.ErrorTypes.NETWORK_ERROR) h.startLoad();
          else if (d.type === Hls.ErrorTypes.MEDIA_ERROR) h.recoverMediaError();
          else {
            var html = state.embedUrl ? '<button class="primary-btn" onclick="forceEmbedFallback()">Open Embed Player</button>' : '';
            if (state.servers.length > 1) html += '<button class="ghost-btn" onclick="tryNextServer()">Try Next Server</button>';
            showError('HLS stream failed on this browser.', html);
          }
        }
      });
      h.loadSource(url);
      h.attachMedia(vid);
    } else {
      state.hlsLevels = [];
      state.audioTracks = [];
      updateQualityAndAudioPills();
      vid.src = url;
      vid.addEventListener('loadedmetadata', function onMetaAudioCheck() {
        vid.removeEventListener('loadedmetadata', onMetaAudioCheck);
        detectAudioSupportAndWarn('');
        startRuntimeAudioProbe();
      });
      if (resumeAtSec > 2) {
        vid.addEventListener('loadedmetadata', function seekOnce() {
          vid.removeEventListener('loadedmetadata', seekOnce);
          try { vid.currentTime = resumeAtSec; } catch (e) {}
        });
      }
      vid.play().catch(function(){});
    }
    startRuntimeAudioProbe();
    detectAudioSupportAndWarn('');
    applyVideoTransform();
  }

  function forceEmbedFallback() {
    if (!state.embedUrl) return;
    destroyHls();
    try { vid.pause(); vid.removeAttribute('src'); vid.load(); } catch (e) {}
    hideOverlay();
    stage.classList.add('is-embed');
    embedFrame.src = state.embedUrl;
  }

  function updateQualityAndAudioPills() {
    var qBtn = document.getElementById('btnQuality');
    var aBtn = document.getElementById('btnAudio');
    var hasQ = state.streamsList.length > 0 || state.hlsLevels.length > 1;
    qBtn.style.display = hasQ ? 'inline-grid' : 'none';
    if (state.streamsList.length) {
      var active = null;
      for (var i = 0; i < state.streamsList.length; i++) {
        if (sameOriginUrl(state.streamsList[i].proxiedUrl || state.streamsList[i].url) === state.activeStreamUrl) { active = state.streamsList[i]; break; }
      }
      qBtn.textContent = (active && active.quality ? active.quality.split(' · ')[0] : 'Quality');
    } else if (state.hls && state.hls.currentLevel >= 0 && state.hlsLevels[state.hls.currentLevel]) {
      qBtn.textContent = (state.hlsLevels[state.hls.currentLevel].height || '') + 'p';
    } else {
      qBtn.textContent = 'Auto';
    }
    var nativeTracks = getBrowserNativeAudioTracks();
    var hasStream = !!state.activeStreamUrl || state.audioTracks.length > 0 || nativeTracks.length > 0 || state.dubsList.length > 0;
    aBtn.style.display = hasStream ? 'inline-grid' : 'none';
    aBtn.classList.toggle('warn', !!state.audioUnsupported);
    var modeShort = { orig: '', stereo: ' · 2.0', boost: ' · Boost', mono: ' · Mono' }[state.audioMode] || '';
    aBtn.textContent = state.audioUnsupported ? 'Audio · Unsupported' : ('Audio' + modeShort);
  }

  /* ── CinePlayer.tsx Popups (spd / q / aud / srv / cc) ── */
  function closePop() {
    ['popSpd','popQual','popAud','popSrv','popCc'].forEach(function(id) {
      document.getElementById(id).classList.remove('on');
    });
    state.activePop = null;
    bumpHud();
  }
  function togglePop(name, e) {
    if (e) e.stopPropagation();
    if (state.activePop === name) { closePop(); return; }
    closePop();
    state.activePop = name;
    renderPop(name);
    var map = { spd:'popSpd', q:'popQual', aud:'popAud', srv:'popSrv', cc:'popCc' };
    document.getElementById(map[name]).classList.add('on');
    stage.classList.add('show');
  }

  function renderPop(name) {
    if (name === 'spd') {
      var box = document.getElementById('popSpd');
      var h = '<div class="zp-ph">Playback Speed</div>';
      for (var i = 0; i < SPEEDS.length; i++) {
        var s = SPEEDS[i];
        h += '<button class="zp-row' + (state.speed === s ? ' on' : '') + '" onclick="setRate(' + s + ');closePop()"><span>' + (s === 1 ? 'Normal' : s + 'x') + '</span>' + (state.speed === s ? '<span class="zp-chk">✓</span>' : '') + '</button>';
      }
      box.innerHTML = h;
    } else if (name === 'q') {
      var boxQ = document.getElementById('popQual');
      var hq = '<div class="zp-ph">Quality &amp; Mirrors</div>';
      if (state.streamsList.length > 0) {
        for (var j = 0; j < state.streamsList.length; j++) {
          var st = state.streamsList[j];
          var su = sameOriginUrl(st.proxiedUrl || st.url);
          var onQ = su === state.activeStreamUrl;
          hq += '<button class="zp-row' + (onQ ? ' on' : '') + '" onclick="pickStreamIdx(' + j + ');closePop()"><span><span>' + escHtml(st.quality || 'HD') + '</span>' + (st.sizeLabel ? '<small>' + escHtml(st.sizeLabel) + '</small>' : '') + '</span>' + (onQ ? '<span class="zp-chk">✓</span>' : '') + '</button>';
        }
      }
      if (state.hls && state.hlsLevels.length > 1 && state.streamsList.length <= 1) {
        var curL = state.hls.currentLevel;
        hq += '<button class="zp-row' + (curL === -1 ? ' on' : '') + '" onclick="state.hls.currentLevel=-1;updateQualityAndAudioPills();closePop()"><span>Auto (ABR)</span>' + (curL === -1 ? '<span class="zp-chk">✓</span>' : '') + '</button>';
        for (var k = 0; k < state.hlsLevels.length; k++) {
          var lv = state.hlsLevels[k];
          hq += '<button class="zp-row' + (curL === k ? ' on' : '') + '" onclick="state.hls.currentLevel=' + k + ';updateQualityAndAudioPills();closePop()"><span>' + (lv.height ? lv.height + 'p' : 'Level ' + (k + 1)) + '</span>' + (curL === k ? '<span class="zp-chk">✓</span>' : '') + '</button>';
        }
      }
      boxQ.innerHTML = hq;
    } else if (name === 'aud') {
      var boxA = document.getElementById('popAud');
      var ha = '<div class="zp-ph"><span>Audio, Channels &amp; Dubs</span><button class="ghost-btn" style="padding:3px 8px;font-size:11px;" onclick="closePop();openSheet(\'set\',\'audio\')">Settings</button></div>';
      if (state.audioUnsupported) {
        ha += '<div style="padding:8px 10px;border-radius:9px;background:rgba(251,113,133,.12);border:1px solid rgba(251,113,133,.35);margin-bottom:6px;font-size:11.5px;color:#fecdd3;">' + escHtml(state.audioUnsupportedReason || 'Audio format not supported in browser') + '</div>';
      }
      ha += '<div class="zp-sec" style="margin-top:4px;">Audio Channel Mode</div><div class="zp-pg" style="margin-bottom:6px;">';
      [['orig','Original'],['stereo','Stereo 2.0'],['boost','Boost +6dB'],['mono','Mono']].forEach(function(md) {
        ha += '<button class="zp-pi' + (state.audioMode === md[0] ? ' on' : '') + '" onclick="setAudioMode(\'' + md[0] + '\');renderPop(\'aud\')">' + md[1] + '</button>';
      });
      ha += '</div>';
      if (state.audioTracks.length) {
        ha += '<div class="zp-sec">HLS Audio Tracks (' + state.audioTracks.length + ')</div>';
        for (var i2 = 0; i2 < state.audioTracks.length; i2++) {
          var t = state.audioTracks[i2];
          var onA = state.hls && state.hls.audioTrack === i2;
          var supported = isAudioCodecSupported(t.audioCodec, t.name);
          var badge = !supported ? '<span class="zp-badge warn">Unsupported</span>' : (t.audioCodec ? '<span class="zp-badge">' + escHtml(t.audioCodec) + '</span>' : '');
          ha += '<button class="zp-row' + (onA ? ' on' : '') + '" onclick="if(state.hls){state.hls.audioTrack=' + i2 + ';detectAudioSupportAndWarn(\'\');}closePop()"><span><span>' + escHtml(t.name || t.lang || 'Track ' + (i2 + 1)) + '</span> ' + badge + '</span>' + (onA ? '<span class="zp-chk">✓</span>' : '') + '</button>';
        }
      }
      var nativeAuds = getBrowserNativeAudioTracks();
      if (nativeAuds.length) {
        ha += '<div class="zp-sec">Video Audio Tracks (' + nativeAuds.length + ')</div>';
        for (var ni = 0; ni < nativeAuds.length; ni++) {
          var nt = nativeAuds[ni];
          var onN = !!nt.enabled;
          var nLabel = nt.label || nt.language || ('Audio Track ' + (ni + 1));
          ha += '<button class="zp-row' + (onN ? ' on' : '') + '" onclick="selectNativeAudioTrack(' + ni + ');closePop()"><span>' + escHtml(nLabel) + '</span>' + (onN ? '<span class="zp-chk">✓</span>' : '') + '</button>';
        }
      } else if (state.activeStreamUrl && state.activeStreamUrl.indexOf('.mkv') !== -1 && !state.audioTracks.length) {
        ha += '<div style="padding:6px 4px;font-size:11px;color:var(--muted);">MKV multi-track switching requires VLC / MX Player or switching to an MP4/HLS mirror below.</div>';
      }
      if (state.dubsList.length) {
        ha += '<div class="zp-sec">Languages &amp; Dubs</div>';
        for (var d = 0; d < state.dubsList.length; d++) {
          var dub = state.dubsList[d];
          var onD = dub.selected || dub.id === state.selectedDub;
          ha += '<button class="zp-row' + (onD ? ' on' : '') + '" onclick="pickDubIdx(' + d + ');closePop()"><span>' + escHtml(dub.label) + '</span>' + (onD ? '<span class="zp-chk">✓</span>' : '') + '</button>';
        }
      }
      if (state.streamsList.length > 1) {
        ha += '<div class="zp-sec">Alternate Quality / Format Mirrors</div>';
        for (var sm = 0; sm < state.streamsList.length; sm++) {
          var stM = state.streamsList[sm];
          var suM = sameOriginUrl(stM.proxiedUrl || stM.url);
          var onM = suM === state.activeStreamUrl;
          var mCodecOk = isAudioCodecSupported('', stM.quality || '');
          var mBadge = !mCodecOk ? '<span class="zp-badge warn">Unsupported Audio</span>' : '';
          ha += '<button class="zp-row' + (onM ? ' on' : '') + '" onclick="pickStreamIdx(' + sm + ');closePop()"><span><span>' + escHtml(stM.quality || 'Stream ' + (sm + 1)) + '</span> ' + mBadge + '</span>' + (onM ? '<span class="zp-chk">✓</span>' : '') + '</button>';
        }
      }
      boxA.innerHTML = ha;
    } else if (name === 'srv') {
      var boxS = document.getElementById('popSrv');
      var hs = '<div class="zp-ph"><span>All Available Servers (' + state.servers.length + ')</span></div>';
      if (state.media && state.media.kind === 'anime') {
        hs += '<div class="zp-pg" style="padding:2px 4px 6px;">';
        ['sub','dub'].forEach(function(m) {
          hs += '<button class="zp-pi' + (state.animeAudioMode === m ? ' on' : '') + '" style="flex:1;" onclick="state.animeAudioMode=\'' + m + '\';extractCurrentMedia();closePop()">' + m.toUpperCase() + '</button>';
        });
        hs += '</div>';
      }
      if (!state.servers.length) {
        hs += '<div style="padding:8px;font-size:12px;color:var(--muted);">Pick a title below or sync from phone to list all servers.</div>';
      }
      for (var sIdx = 0; sIdx < state.servers.length; sIdx++) {
        var srv = state.servers[sIdx];
        var isCur = srv.id === state.serverId;
        var tagsHtml = (srv.tags || []).slice(0, 2).map(function(tg){ return '<span class="zp-badge">' + escHtml(tg) + '</span>'; }).join(' ');
        hs += '<button class="zp-row' + (isCur ? ' on' : '') + '" onclick="pickServerIdx(' + sIdx + ');closePop()"><span><div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;"><span>' + escHtml(srv.name || srv.label) + '</span>' + tagsHtml + '</div></span>' + (isCur ? '<span class="zp-chk">✓</span>' : '') + '</button>';
      }
      boxS.innerHTML = hs;
    } else if (name === 'cc') {
      var boxC = document.getElementById('popCc');
      var hc = '<div class="zp-ph"><span>Subtitles (' + state.subsList.length + ')</span><button class="ghost-btn" style="padding:3px 8px;font-size:11px;" onclick="closePop();openSheet(\'set\',\'subs\')">Customize</button></div>';
      hc += '<input class="zp-inp" placeholder="Filter subtitle language..." value="' + escHtml(state.subSearch) + '" oninput="state.subSearch=this.value;renderPop(\'cc\')" />';
      hc += '<button class="zp-row' + (!state.ccEnabled ? ' on' : '') + '" onclick="onSubtitlePick(\'\');closePop()"><span>Off</span>' + (!state.ccEnabled ? '<span class="zp-chk">✓</span>' : '') + '</button>';
      state._ccUrls = [];
      state._ccLangs = [];
      var groups = {};
      for (var u = 0; u < state.subsList.length; u++) {
        var tr = state.subsList[u];
        var langKey = tr.lang || tr.language || tr.label || 'Subtitle';
        if (state.subSearch && langKey.toLowerCase().indexOf(state.subSearch.toLowerCase()) === -1) continue;
        if (!groups[langKey]) groups[langKey] = [];
        groups[langKey].push(tr);
      }
      Object.keys(groups).forEach(function(gKey) {
        var list = groups[gKey];
        if (list.length === 1) {
          var sub = list[0];
          var su = sameOriginUrl(sub.proxiedVttUrl || sub.url || '');
          var uIdx = state._ccUrls.push(su) - 1;
          var onSub = state.ccEnabled && su === state.selectedSubUrl;
          hc += '<button class="zp-row' + (onSub ? ' on' : '') + '" onclick="pickCcUrlIdx(' + uIdx + ');closePop()"><span>' + escHtml(gKey) + (sub.source ? '<small>' + escHtml(sub.source) + '</small>' : '') + '</span>' + (onSub ? '<span class="zp-chk">✓</span>' : '') + '</button>';
        } else {
          var lIdx = state._ccLangs.push(gKey) - 1;
          var isExp = state.expandedLang === gKey;
          hc += '<button class="zp-row" onclick="toggleCcLangIdx(' + lIdx + ')"><span>' + escHtml(gKey) + ' (' + list.length + ')</span><span>' + (isExp ? '▲' : '▼') + '</span></button>';
          hc += '<div class="zp-sub-group' + (isExp ? ' open' : '') + '">';
          for (var z = 0; z < list.length; z++) {
            var item = list[z];
            var iu = sameOriginUrl(item.proxiedVttUrl || item.url || '');
            var iuIdx = state._ccUrls.push(iu) - 1;
            var onItem = state.ccEnabled && iu === state.selectedSubUrl;
            hc += '<button class="zp-row' + (onItem ? ' on' : '') + '" onclick="pickCcUrlIdx(' + iuIdx + ');closePop()"><span>' + escHtml(item.label || gKey) + (item.source ? '<small>' + escHtml(item.source) + '</small>' : '') + '</span>' + (onItem ? '<span class="zp-chk">✓</span>' : '') + '</button>';
          }
          hc += '</div>';
        }
      });
      boxC.innerHTML = hc;
    }
  }

  function pickStreamIdx(idx) {
    var st = state.streamsList[idx];
    if (!st) return;
    var pos = vid.currentTime || 0;
    document.getElementById('cpSpec').textContent = (st.quality || 'HD') + (st.specTag ? ' · ' + st.specTag : '');
    document.getElementById('cpSpec').style.display = 'inline-block';
    loadVideoUrl(st.proxiedUrl || st.url, pos, st.format || '');
  }
  function pickDubId(dId) { state.selectedDub = dId; extractCurrentMedia(); }
  function pickDubIdx(idx) { var d = state.dubsList[idx]; if (d) pickDubId(d.id); }
  function pickServerIdx(idx) { var s = state.servers[idx]; if (s) pickServer(s.id); }
  function pickCcUrlIdx(idx) { var u = (state._ccUrls || [])[idx] || ''; onSubtitlePick(u); }
  function toggleCcLangIdx(idx) {
    var gKey = (state._ccLangs || [])[idx] || '';
    state.expandedLang = (state.expandedLang === gKey) ? '' : gKey;
    renderPop('cc');
  }

  /* ── CinePlayer.tsx Settings & Episodes Modal Sheet ── */
  function openSheet(kind, initialTab) {
    state.sheetTab = initialTab || 'video';
    var wrap = document.getElementById('zpSheetWrap');
    var titleEl = document.getElementById('zpSheetTitle');
    titleEl.textContent = kind === 'eps' ? 'Episodes' : 'Settings';
    renderSheetBody(kind);
    wrap.classList.add('on');
  }
  function closeSheet() {
    document.getElementById('zpSheetWrap').classList.remove('on');
    bumpHud();
  }
  function renderSheetBody(kind) {
    var body = document.getElementById('zpSheetBody');
    if (kind === 'eps' && state.media) {
      var m = state.media;
      var he = '';
      if (m.kind === 'tv' && m.seasons && m.seasons.length) {
        he += '<div class="zp-sec">Season</div><div class="zp-pg">';
        m.seasons.forEach(function(s) {
          if (s.seasonNumber <= 0) return;
          he += '<button class="zp-pi' + (m.season === s.seasonNumber ? ' on' : '') + '" onclick="state.media.season=' + s.seasonNumber + ';state.media.episode=1;renderSheetBody(\'eps\');extractCurrentMedia()">Season ' + s.seasonNumber + '</button>';
        });
        he += '</div>';
      }
      var maxEp = 24;
      if (m.kind === 'tv' && m.seasons) {
        var sMatch = m.seasons.filter(function(x){ return x.seasonNumber === m.season; })[0];
        if (sMatch && sMatch.episodeCount) maxEp = sMatch.episodeCount;
      } else if (m.kind === 'anime') maxEp = m.episodes || 12;
      he += '<div class="zp-sec">Episodes</div><div class="ep-grid">';
      for (var ep = 1; ep <= Math.min(maxEp, 120); ep++) {
        he += '<button class="ep-btn' + (m.episode === ep ? ' active' : '') + '" onclick="state.media.episode=' + ep + ';closeSheet();extractCurrentMedia()">E' + ep + '</button>';
      }
      he += '</div>';
      body.innerHTML = he;
      return;
    }

    var t = state.sheetTab || 'video';
    var hs = '<div class="zp-tabs">';
    [['video','Video'],['audio','Audio'],['picture','Picture'],['subs','Captions'],['info','Video Info']].forEach(function(pair) {
      hs += '<button class="zp-tab' + (t === pair[0] ? ' on' : '') + '" onclick="state.sheetTab=\'' + pair[0] + '\';renderSheetBody(\'set\')">' + pair[1] + '</button>';
    });
    hs += '</div>';

    if (t === 'video') {
      hs += '<div class="zp-sec">Aspect Ratio</div><div class="zp-pg">';
      ['Fit','Fill','Stretch'].forEach(function(a) {
        hs += '<button class="zp-pi' + (state.aspect === a ? ' on' : '') + '" onclick="state.aspect=\'' + a + '\';applyVideoTransform();renderSheetBody(\'set\')">' + a + '</button>';
      });
      hs += '</div><div class="zp-sec">Zoom (' + state.zoom + '%)</div><input type="range" min="100" max="150" step="5" value="' + state.zoom + '" oninput="state.zoom=+this.value;applyVideoTransform();renderSheetBody(\'set\')" />';
      hs += '<button class="zp-row' + (state.flip ? ' on' : '') + '" onclick="state.flip=!state.flip;applyVideoTransform();renderSheetBody(\'set\')"><span>Mirror Video</span><span>' + (state.flip ? 'ON' : 'OFF') + '</span></button>';
    } else if (t === 'audio') {
      if (state.audioUnsupported) {
        hs += '<div style="padding:10px;border-radius:10px;background:rgba(251,113,133,.12);border:1px solid rgba(251,113,133,.4);color:#fecdd3;font-size:12px;">' + escHtml(state.audioUnsupportedReason || 'Audio format unsupported in this browser.') + '<div style="margin-top:8px;display:flex;gap:8px;"><button class="zp-pi" onclick="copyActiveDirectUrl()">Copy Stream URL (VLC / MX)</button></div></div>';
      }
      hs += '<div class="zp-sec">Channel &amp; Output Mode</div><div class="zp-pg">';
      [['orig','Original'],['stereo','Stereo 2.0'],['boost','Boost +6dB'],['mono','Mono 1.0']].forEach(function(md) {
        hs += '<button class="zp-pi' + (state.audioMode === md[0] ? ' on' : '') + '" onclick="setAudioMode(\'' + md[0] + '\');renderSheetBody(\'set\')">' + md[1] + '</button>';
      });
      hs += '</div>';
      if (state.audioTracks.length) {
        hs += '<div class="zp-sec">HLS Audio Tracks (' + state.audioTracks.length + ')</div>';
        for (var ai = 0; ai < state.audioTracks.length; ai++) {
          var atr = state.audioTracks[ai];
          var aOn = state.hls && state.hls.audioTrack === ai;
          var aOk = isAudioCodecSupported(atr.audioCodec, atr.name);
          var aBdg = !aOk ? '<span class="zp-badge warn">Unsupported</span>' : (atr.audioCodec ? '<span class="zp-badge">' + escHtml(atr.audioCodec) + '</span>' : '');
          hs += '<button class="zp-row' + (aOn ? ' on' : '') + '" onclick="if(state.hls){state.hls.audioTrack=' + ai + ';detectAudioSupportAndWarn(\'\');}renderSheetBody(\'set\')"><span><span>' + escHtml(atr.name || atr.lang || 'Track ' + (ai + 1)) + '</span> ' + aBdg + '</span>' + (aOn ? '<span class="zp-chk">✓</span>' : '') + '</button>';
        }
      }
      var natAud = getBrowserNativeAudioTracks();
      if (natAud.length) {
        hs += '<div class="zp-sec">Container Audio Tracks (' + natAud.length + ')</div>';
        for (var nai = 0; nai < natAud.length; nai++) {
          var natTr = natAud[nai];
          var natOn = !!natTr.enabled;
          hs += '<button class="zp-row' + (natOn ? ' on' : '') + '" onclick="selectNativeAudioTrack(' + nai + ');renderSheetBody(\'set\')"><span>' + escHtml(natTr.label || natTr.language || 'Track ' + (nai + 1)) + '</span>' + (natOn ? '<span class="zp-chk">✓</span>' : '') + '</button>';
        }
      }
      if (state.dubsList.length) {
        hs += '<div class="zp-sec">Server Audio / Dubs</div>';
        for (var di = 0; di < state.dubsList.length; di++) {
          var dItem = state.dubsList[di];
          var dOn = dItem.selected || dItem.id === state.selectedDub;
          hs += '<button class="zp-row' + (dOn ? ' on' : '') + '" onclick="pickDubIdx(' + di + ');closeSheet()"><span>' + escHtml(dItem.label) + '</span>' + (dOn ? '<span class="zp-chk">✓</span>' : '') + '</button>';
        }
      }
      if (!state.audioTracks.length && !natAud.length && !state.dubsList.length) {
        hs += '<div style="font-size:11.5px;color:var(--muted);padding:4px 2px;">Browser exposed 1 default audio track. Use Stereo 2.0 / Boost above, or switch mirror in Quality if MKV audio is silent.</div>';
      }
    } else if (t === 'picture') {
      hs += '<div class="zp-sec">Visual Shaders</div><div class="zp-pg">';
      [['off','Default'],['vibrant','Vibrance'],['cinema','Cinema HDR'],['sharp','Crisp'],['warm','Warm']].forEach(function(p) {
        hs += '<button class="zp-pi' + (state.vfx.preset === p[0] ? ' on' : '') + '" onclick="state.vfx.preset=\'' + p[0] + '\';applyVideoTransform();renderSheetBody(\'set\')">' + p[1] + '</button>';
      });
      hs += '</div>';
    } else if (t === 'subs') {
      var curP = CAP_PRESETS[state.capPreset] || CAP_PRESETS[0];
      hs += '<div class="zp-prev-box"><span style="font-family:' + curP.font + ';color:' + curP.color + ';background:' + curP.bg + ';text-shadow:' + curP.shadow + ';padding:3px 9px;border-radius:6px;font-size:' + state.subSizePx + 'px;">Caption Preview</span></div>';
      hs += '<div class="zp-sec">Style Preset</div><div class="zp-pg">';
      CAP_PRESETS.forEach(function(pr, idx) {
        hs += '<button class="zp-pi' + (state.capPreset === idx ? ' on' : '') + '" onclick="state.capPreset=' + idx + ';applyCaptionStyle();renderSheetBody(\'set\')">' + pr.name + '</button>';
      });
      hs += '</div><div class="zp-sec">Font Size</div><div class="zp-pg">';
      [['Small',15],['Medium',18],['Large',23],['XL',28]].forEach(function(sz) {
        hs += '<button class="zp-pi' + (state.subSizePx === sz[1] ? ' on' : '') + '" onclick="state.subSizePx=' + sz[1] + ';applyCaptionStyle();renderSheetBody(\'set\')">' + sz[0] + '</button>';
      });
      hs += '</div><div class="zp-sec">Subtitle Sync Offset (' + state.subOffset.toFixed(1) + 's)</div><div class="zp-pg">';
      [-1.0, -0.5, -0.1, 0, 0.1, 0.5, 1.0].forEach(function(d) {
        hs += '<button class="zp-pi" onclick="state.subOffset=' + (d === 0 ? '0' : 'Math.round((state.subOffset + (' + d + ')) * 10) / 10') + ';renderActiveCue();renderSheetBody(\'set\')">' + (d === 0 ? 'Reset' : (d > 0 ? '+' + d : d)) + '</button>';
      });
      hs += '</div>';
    } else if (t === 'info') {
      var resStr = (vid.videoWidth && vid.videoHeight) ? (vid.videoWidth + ' x ' + vid.videoHeight) : 'Auto';
      hs += '<div class="zp-row"><span>Resolution</span><span>' + resStr + '</span></div>';
      hs += '<div class="zp-row"><span>Active Server</span><span>' + escHtml(state.serverId) + '</span></div>';
      hs += '<div class="zp-row"><span>Stream Quality</span><span>' + escHtml(state.streamSpecText || document.getElementById('cpSpec').textContent || 'Auto') + '</span></div>';
      hs += '<div class="zp-row"><span>Streams / Captions</span><span>' + state.streamsList.length + ' streams · ' + state.subsList.length + ' subs</span></div>';
      hs += '<div class="zp-row"><span>LAN Origin</span><span>' + escHtml(window.location.origin) + '</span></div>';
    }
    body.innerHTML = hs;
  }

  /* ── Servers Loader & Switcher (All Movie / TV / Anime / Plugin Servers) ── */
  function renderServersUi() {
    var curObj = state.servers.filter(function(s){ return s.id === state.serverId; })[0];
    document.getElementById('lblActiveServer').textContent = (curObj ? (curObj.name || curObj.label) : state.serverId) + ' (' + state.servers.length + ')';
    var grid = document.getElementById('srvGrid');
    grid.innerHTML = '';
    for (var i = 0; i < state.servers.length; i++) {
      (function(s) {
        var btn = document.createElement('button');
        btn.className = 'srv-chip' + (s.id === state.serverId ? ' active' : '');
        var tags = (s.tags || []).slice(0, 3).join(' · ') || (s.isDirect ? 'Direct' : 'Embed');
        btn.innerHTML = '<div class="srv-chip-name">' + escHtml(s.name || s.label) + '</div><div class="srv-chip-tags">' + escHtml(tags) + '</div>';
        btn.onclick = function() { pickServer(s.id); };
        grid.appendChild(btn);
      })(state.servers[i]);
    }
    document.getElementById('extractorPanel').style.display = state.servers.length ? 'block' : 'none';
  }

  function pickServer(srvId) {
    state.serverId = srvId;
    renderServersUi();
    extractCurrentMedia();
  }

  function tryNextServer() {
    if (!state.servers.length) return;
    var idx = -1;
    for (var i = 0; i < state.servers.length; i++) if (state.servers[i].id === state.serverId) { idx = i; break; }
    var next = state.servers[(idx + 1) % state.servers.length];
    if (next) pickServer(next.id);
  }

  function loadAllServersForCurrentMedia(autoExtract) {
    var m = state.media;
    if (!m) return;
    var ep = m.kind === 'anime'
      ? ('/api/anime/servers?id=' + m.id + '&ep=' + m.episode + '&audio=' + encodeURIComponent(state.animeAudioMode))
      : ('/api/movies/servers?id=' + m.id + '&type=' + encodeURIComponent(m.kind) + '&season=' + m.season + '&episode=' + m.episode);
    fetch(ep).then(function(r){ return r.json(); }).then(function(d) {
      state.servers = d.servers || [];
      if (state.servers.length && !state.servers.some(function(s){ return s.id === state.serverId; })) {
        if (autoExtract) state.serverId = state.servers[0].id;
      }
      renderServersUi();
      if (autoExtract) extractCurrentMedia();
    }).catch(function(){});
  }

  function applyNowPlaying(np) {
    if (!np || !np.streamUrl) {
      showError('Start playing on your phone or pick a Movie / Anime below.', '');
      return;
    }
    document.getElementById('cpTitle').textContent = np.title || 'Zenkai CinePlayer';
    document.getElementById('cpSubtitle').textContent = (np.episodeTitle || 'Phone LAN Sync');
    state.embedUrl = '';
    state.streamsList = np.streams || [];
    state.dubsList = [];
    if (np.anilistId && np.anilistId > 0) {
      state.animeAudioMode = np.audioMode || 'sub';
      state.media = { kind: 'anime', id: np.anilistId, title: np.title, season: 1, episode: np.episode || 1, episodes: 12 };
    } else if (np.tmdbId && np.tmdbId > 0) {
      var mKind = (np.mediaType === 'tv') ? 'tv' : 'movie';
      state.media = { kind: mKind, id: np.tmdbId, title: np.title, season: np.season || 1, episode: np.episode || 1, seasons: [] };
      document.getElementById('btnEpisodesTop').style.display = mKind === 'tv' ? 'inline-grid' : 'none';
      document.getElementById('btnPrevEp').style.display = (mKind === 'tv' && np.episode > 1) ? 'inline-grid' : 'none';
      document.getElementById('btnNextEp').style.display = mKind === 'tv' ? 'inline-grid' : 'none';
    }
    if (np.serverId) state.serverId = np.serverId;
    loadAllServersForCurrentMedia(false);
    populateSubtitles(np.subtitles && np.subtitles.length ? np.subtitles : (np.subtitleUrl ? [{ label: 'Subtitles', proxiedVttUrl: np.subtitleUrl, url: np.subtitleUrl }] : []));
    loadVideoUrl(np.streamUrl, 0, np.isHls ? 'hls' : '');
  }

  function syncFromPhone() {
    fetch('/status').then(function(r){ return r.json(); }).then(function(d) {
      if (d && d.nowPlaying) applyNowPlaying(d.nowPlaying);
      else showError('Nothing playing on phone yet. Pick a title below.', '');
    }).catch(function(){});
  }

  /* ── Movies, TV & Anime LAN Catalog + Server Extraction ── */
  function switchTab(tab) {
    state.tab = tab;
    document.getElementById('tabNow').classList.toggle('active', tab === 'now');
    document.getElementById('tabMovies').classList.toggle('active', tab === 'movies');
    document.getElementById('tabAnime').classList.toggle('active', tab === 'anime');
    document.getElementById('catalogPanel').style.display = tab === 'now' ? 'none' : 'block';
    document.getElementById('btnSubAudio').style.display = tab === 'anime' ? 'inline-flex' : 'none';
    if (tab === 'movies') {
      if (!document.getElementById('searchBox').value.trim()) loadTrendingMovies();
    } else if (tab === 'anime') {
      if (!document.getElementById('searchBox').value.trim()) loadTrendingAnime();
    } else {
      syncFromPhone();
    }
  }
  function loadTrendingMovies() {
    document.getElementById('catalogLabel').textContent = 'Trending Movies & Series';
    fetch('/api/movies/trending?type=all').then(function(r){ return r.json(); }).then(function(d){ renderCatalogCards(d.items || [], 'tmdb'); });
  }
  function loadTrendingAnime() {
    document.getElementById('catalogLabel').textContent = 'Trending Anime';
    fetch('/api/anime/search?q=').then(function(r){ return r.json(); }).then(function(d){ renderCatalogCards(d.items || [], 'anime'); });
  }
  function runSearch() {
    var q = document.getElementById('searchBox').value.trim();
    if (state.tab === 'anime') {
      document.getElementById('catalogLabel').textContent = q ? ('Anime: ' + q) : 'Trending Anime';
      fetch('/api/anime/search?q=' + encodeURIComponent(q)).then(function(r){ return r.json(); }).then(function(d){ renderCatalogCards(d.items || [], 'anime'); });
    } else {
      if (state.tab === 'now') switchTab('movies');
      document.getElementById('catalogLabel').textContent = q ? ('Results: ' + q) : 'Trending';
      var ep = q ? ('/api/movies/search?q=' + encodeURIComponent(q)) : '/api/movies/trending?type=all';
      fetch(ep).then(function(r){ return r.json(); }).then(function(d){ renderCatalogCards(d.items || [], 'tmdb'); });
    }
  }
  function renderCatalogCards(items, mode) {
    var grid = document.getElementById('mediaGrid');
    grid.innerHTML = '';
    items.forEach(function(item) {
      var card = document.createElement('div');
      card.className = 'media-card';
      card.innerHTML = '<img class="media-poster" loading="lazy" src="' + escHtml(item.poster || '') + '" />' +
        '<div class="media-info"><div class="media-name">' + escHtml(item.title) + '</div>' +
        '<div class="media-sub">' + escHtml((item.type || (mode === 'anime' ? 'ANIME' : 'MOVIE')).toUpperCase()) + (item.year ? ' · ' + item.year : '') + '</div></div>';
      card.onclick = function() {
        window.scrollTo({ top: 0, behavior: 'smooth' });
        if (mode === 'anime') selectAnime(item.id, item.title);
        else selectMovieOrTv(item.type || 'movie', item.id, item.title, item.year);
      };
      grid.appendChild(card);
    });
  }

  function selectMovieOrTv(type, id, title, year) {
    var isTv = type === 'tv';
    state.media = { kind: isTv ? 'tv' : 'movie', id: id, title: title, year: year || '', season: 1, episode: 1, imdbId: '', seasons: [] };
    state.selectedDub = '';
    document.getElementById('btnEpisodesTop').style.display = isTv ? 'inline-grid' : 'none';
    document.getElementById('btnPrevEp').style.display = 'none';
    document.getElementById('btnNextEp').style.display = isTv ? 'inline-grid' : 'none';
    fetch('/api/movies/details?type=' + encodeURIComponent(type) + '&id=' + id)
      .then(function(r){ return r.json(); })
      .then(function(d) {
        if (state.media && state.media.id === id) {
          state.media.imdbId = d.imdbId || '';
          state.media.year = d.year || state.media.year;
          state.media.seasons = d.seasons || [];
        }
        loadAllServersForCurrentMedia(true);
      }).catch(function() { loadAllServersForCurrentMedia(true); });
  }

  function selectAnime(id, title) {
    state.media = { kind: 'anime', id: id, title: title, season: 1, episode: 1, episodes: 12 };
    document.getElementById('btnEpisodesTop').style.display = 'inline-grid';
    document.getElementById('btnPrevEp').style.display = 'none';
    document.getElementById('btnNextEp').style.display = 'inline-grid';
    fetch('/api/anime/details?id=' + id).then(function(r){ return r.json(); }).then(function(d) {
      if (state.media && state.media.id === id) state.media.episodes = d.episodes || 12;
    }).catch(function(){});
    loadAllServersForCurrentMedia(true);
  }

  function stepEpisode(delta) {
    if (!state.media || state.media.kind === 'movie') return;
    var next = state.media.episode + delta;
    if (next < 1) return;
    state.media.episode = next;
    document.getElementById('btnPrevEp').style.display = next > 1 ? 'inline-grid' : 'none';
    extractCurrentMedia();
  }

  function toggleAnimeAudioMode() {
    state.animeAudioMode = state.animeAudioMode === 'sub' ? 'dub' : 'sub';
    document.getElementById('btnSubAudio').textContent = 'Audio: ' + state.animeAudioMode.toUpperCase();
    if (state.media && state.media.kind === 'anime') loadAllServersForCurrentMedia(true);
  }

  function extractCurrentMedia() {
    var m = state.media;
    if (!m) return;
    document.getElementById('cpTitle').textContent = m.title;
    var epTag = m.kind === 'movie' ? 'Movie' : (m.kind === 'anime' ? 'Episode ' + m.episode : 'S' + m.season + ' E' + m.episode);
    document.getElementById('cpSubtitle').textContent = epTag + ' · ' + state.serverId;
    document.getElementById('extractStatus').textContent = 'Extracting stream on ' + state.serverId + '...';
    setBusy(true, 'Extracting ' + m.title + ' (' + state.serverId + ')...');
    renderServersUi();

    var url = m.kind === 'anime'
      ? ('/api/anime/stream?id=' + m.id + '&ep=' + m.episode + '&server=' + encodeURIComponent(state.serverId) + '&audio=' + encodeURIComponent(state.animeAudioMode))
      : ('/api/movies/stream?tmdbId=' + m.id + '&type=' + m.kind + '&season=' + m.season + '&episode=' + m.episode + '&server=' + encodeURIComponent(state.serverId) + '&title=' + encodeURIComponent(m.title) + (m.imdbId ? '&imdbId=' + encodeURIComponent(m.imdbId) : '') + (m.year ? '&year=' + encodeURIComponent(m.year) : '') + (state.selectedDub ? '&dub=' + encodeURIComponent(state.selectedDub) : ''));

    fetch(url).then(function(r){ return r.json(); }).then(function(res) {
      state.embedUrl = (res && res.embedUrl) || '';
      state.dubsList = (res && res.dubs) || [];
      var dubRow = document.getElementById('dubRow');
      dubRow.innerHTML = '';
      state.dubsList.forEach(function(d) {
        var b = document.createElement('button');
        b.className = 'ghost-btn';
        if (d.selected || d.id === state.selectedDub) b.style.borderColor = '#e50914';
        b.textContent = d.label;
        b.onclick = function() { pickDubId(d.id); };
        dubRow.appendChild(b);
      });

      if (res && res.success && (res.proxiedUrl || (res.streams && res.streams.length))) {
        state.streamsList = (res.streams && res.streams.length) ? res.streams : [{ quality: res.quality || 'HD', proxiedUrl: res.proxiedUrl, format: res.format || 'mp4' }];
        var mainUrl = res.proxiedUrl || state.streamsList[0].proxiedUrl || state.streamsList[0].url;
        state.streamSpecText = (res.quality || 'HD');
        var specEl = document.getElementById('cpSpec');
        specEl.textContent = state.streamSpecText;
        specEl.style.display = 'inline-block';
        document.getElementById('extractStatus').textContent = 'Ready · ' + state.streamsList.length + ' mirror(s), ' + ((res.subtitles || []).length) + ' sub(s)';
        populateSubtitles(res.subtitles || []);
        loadVideoUrl(mainUrl, 0, state.streamsList[0].format || res.format || '');
      } else if (state.embedUrl) {
        document.getElementById('extractStatus').textContent = 'Direct stream unavailable · Running embed fallback';
        populateSubtitles((res && res.subtitles) || []);
        forceEmbedFallback();
      } else {
        document.getElementById('extractStatus').textContent = (res && res.error) || 'No streams returned on ' + state.serverId;
        showError((res && res.error) || 'Unavailable on ' + state.serverId, '<button class="primary-btn" onclick="tryNextServer()">Try Next Server</button>');
      }
    }).catch(function() {
      showError('Connection failed on ' + state.serverId, '<button class="primary-btn" onclick="tryNextServer()">Try Next Server</button>');
    });
  }

  // Boot cleanly
  applyCaptionStyle();
  document.getElementById('lanOriginLbl').textContent = window.location.origin + ' · $reqCount served';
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
