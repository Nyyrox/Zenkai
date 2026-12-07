import { useEffect, useState, useCallback } from 'react'
import { Link } from 'react-router-dom'
import { LOGO_URL } from '../lib/constants'
import {
  Download,
  CheckCircle2,
  AlertCircle,
  Shield,
  Zap,
  Lock,
  ArrowLeft,
  Copy,
  Check,
  Sparkles,
  Layers,
  CircleHelp,
  RefreshCw,
  Server,
  Terminal,
  Trash2,
} from 'lucide-react'
import { useCompanion, LATEST_EXTENSION_VERSION } from '../lib/useCompanion'
import { useHelperBridge, refreshHelperToken, getHelperBaseUrl } from '../lib/helperClient'
import { ExtensionHubPanel } from '../components/ExtensionHubPanel'
import { isDesktopApp } from '../lib/shield'
import { toast } from '../lib/toast'
import { cn } from '../lib/utils'

interface EngineLogItem {
  id: number
  time: string
  level: string
  tag: string
  message: string
}

const PREINSTALLED_SERVERS = [
  { name: 'MovieBox (Direct HLS)', desc: '4K/1080p H.264 native + signed auth token' },
  { name: 'Regional HLS (Direct)', desc: 'Auto-picks Hindi, Tamil, Telugu & Dual Audio dubs' },
  { name: 'HDHub4u (Direct)', desc: 'IMDb-verified VidHide, HubCloud, GDFlix & R2 streams' },
  { name: 'MoviesDrive (Direct)', desc: 'Fast HubCloud & GDFlix multi-mirror movie/TV extractor' },
  { name: 'Bollyflix (Regional)', desc: 'Hindi/Dual-Audio WordPress + SIDEX extractor' },
  { name: 'RogMovies (Direct)', desc: 'Hindi & Bollywood multi-domain direct CDN resolver' },
  { name: 'Anime Direct Suite', desc: 'MegaPlay, Vidstream, FlixCloud, ACDN, AnimeSalt 1/2' },
  { name: 'Desktop Download Bridge', desc: 'Resumable HTTP 206 downloads via Companion v1.3.0' },
] as const

export default function ExtensionPage() {
  const companion = useCompanion()
  const bridge = useHelperBridge()
  const desktop = isDesktopApp()
  const [copied, setCopied] = useState(false)
  const [refreshingToken, setRefreshingToken] = useState(false)
  const [restartingEngine, setRestartingEngine] = useState(false)
  const [logs, setLogs] = useState<EngineLogItem[]>([])

  const loadLogs = useCallback(async () => {
    try {
      if (window.zenkai?.server?.logs) {
        const items = await window.zenkai.server.logs()
        setLogs(items.slice(-50).reverse())
        return
      }
      const res = await fetch(`${getHelperBaseUrl()}/api/logs`, { cache: 'no-store' })
      if (res.ok) {
        const data = (await res.json()) as { logs?: EngineLogItem[] }
        if (Array.isArray(data.logs)) {
          setLogs(data.logs.slice(-50).reverse())
        }
      }
    } catch {}
  }, [])

  useEffect(() => {
    if (!desktop && !bridge.connected) return
    void loadLogs()
    const timer = window.setInterval(() => void loadLogs(), 2500)
    return () => window.clearInterval(timer)
  }, [desktop, bridge.connected, loadLogs])

  const handleRefreshToken = async () => {
    setRefreshingToken(true)
    try {
      const ok = await refreshHelperToken()
      await loadLogs()
      toast(ok ? 'MovieBox auth token refreshed.' : 'Could not refresh token.', ok ? 'success' : 'error')
    } finally {
      setRefreshingToken(false)
    }
  }

  const handleRestartEngine = async () => {
    if (!window.zenkai?.server?.restart) return
    setRestartingEngine(true)
    try {
      const stats = await window.zenkai.server.restart()
      await loadLogs()
      toast(
        stats.running
          ? `Local server restarted on port ${stats.port}.`
          : 'Local server restart failed.',
        stats.running ? 'success' : 'error',
      )
    } finally {
      setRestartingEngine(false)
    }
  }

  const handleClearLogs = async () => {
    try {
      if (window.zenkai?.server?.clearLogs) {
        await window.zenkai.server.clearLogs()
      } else {
        await fetch(`${getHelperBaseUrl()}/api/logs/clear`, { method: 'POST' })
      }
      setLogs([])
    } catch {}
  }

  const copyUrl = (value: string, msg: string) => {
    navigator.clipboard.writeText(value)
    setCopied(true)
    toast(msg)
    setTimeout(() => setCopied(false), 2000)
  }

  return (
    <div className="relative min-h-screen bg-[#08090d] text-foreground">
      <div className="pointer-events-none absolute -top-40 left-1/2 -z-10 h-[500px] w-[800px] -translate-x-1/2 rounded-full bg-accent/15 blur-[120px]" />
      <div className="pointer-events-none absolute top-1/3 left-1/4 -z-10 h-[400px] w-[500px] rounded-full bg-emerald-500/10 blur-[130px]" />

      <main className="mx-auto max-w-4xl px-4 pb-28 pt-24 sm:px-6 sm:pt-28">
        <Link
          to="/browse?tab=extensions"
          className="mb-8 inline-flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-muted transition hover:text-foreground"
        >
          <ArrowLeft className="size-4" /> Back to Extensions Browser
        </Link>

        {/* Hero */}
        <div className="text-center">
          <div className="mx-auto mb-5 flex size-16 items-center justify-center rounded-2xl bg-black/40 ring-1 ring-white/10 shadow-xl">
            <img src={LOGO_URL} alt="Zenkai" className="size-12 object-contain drop-shadow" />
          </div>

          <div className="inline-flex items-center gap-2 rounded-full border border-accent/30 bg-accent/10 px-3.5 py-1.5 text-xs font-bold text-accent">
            <Sparkles className="size-3.5" />
            {desktop
              ? `Windows Built-In Companion v${LATEST_EXTENSION_VERSION} • Pre-Installed Local Server`
              : 'Manifest V3 • Zero Proxy P2P Engine'}
          </div>

          <h1 className="mt-5 font-display text-3xl font-extrabold tracking-tight text-foreground sm:text-5xl">
            {desktop ? 'Zenkai Desktop Engine' : 'Zenkai Stream Companion'}
          </h1>
          <p className="mx-auto mt-4 max-w-2xl text-sm leading-relaxed text-muted sm:text-base">
            {desktop
              ? 'All extension CDN rules (v1.3.0) and the local multi-server resolver engine come pre-installed natively inside Zenkai Windows. No external browser extension or helper setup required.'
              : 'Unlock authentic 4K and 1080p high-bitrate streaming with zero proxy latency. Stream directly from original Anime (MegaPlay, FlixCloud, AnimeSalt, ACDN) and Movies (MovieBox, Hakunaymatata, BCDNXW) CDNs.'}
          </p>

          {/* Live status banner */}
          <div className="mx-auto mt-8 max-w-2xl">
            {desktop ? (
              <div className="rounded-2xl border border-emerald-500/25 bg-emerald-500/10 p-5 text-left shadow-lg shadow-emerald-950/20">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div className="flex items-center gap-3">
                    <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-emerald-500/20 text-emerald-400">
                      <CheckCircle2 className="size-6" />
                    </div>
                    <div>
                      <h3 className="text-sm font-bold text-emerald-300">
                        Built-In Companion v{companion.version || LATEST_EXTENSION_VERSION} &amp; Local Server Active
                      </h3>
                      <p className="text-xs text-emerald-200/80">
                        {bridge.connected
                          ? `Engine online on port ${bridge.port} · ${bridge.requests ?? 0} request(s) served · ${bridge.tokenCached ? 'MovieBox token cached' : 'Token ready on demand'}`
                          : 'Chromium webRequest header engine active; local bridge standby.'}
                      </p>
                    </div>
                  </div>
                  <span className="inline-flex items-center gap-1.5 rounded-full bg-emerald-500/20 px-3 py-1 text-[11px] font-bold text-emerald-300">
                    <span className="size-2 rounded-full bg-emerald-400 animate-pulse" />
                    {bridge.connected ? 'ONLINE' : 'STANDBY'}
                  </span>
                </div>

                <div className="mt-4 flex flex-wrap gap-2">
                  <button
                    type="button"
                    onClick={handleRefreshToken}
                    disabled={refreshingToken}
                    className="inline-flex items-center gap-1.5 rounded-full border border-emerald-400/30 bg-emerald-500/15 px-3.5 py-2 text-xs font-semibold text-emerald-200 transition hover:bg-emerald-500/25 disabled:opacity-50"
                  >
                    <RefreshCw className={cn('size-3.5', refreshingToken && 'animate-spin')} />
                    Refresh MovieBox Token
                  </button>
                  <button
                    type="button"
                    onClick={handleRestartEngine}
                    disabled={restartingEngine}
                    className="inline-flex items-center gap-1.5 rounded-full border border-white/15 bg-white/5 px-3.5 py-2 text-xs font-semibold text-foreground transition hover:bg-white/10 disabled:opacity-50"
                  >
                    <Server className="size-3.5" />
                    {restartingEngine ? 'Restarting...' : 'Restart Server'}
                  </button>
                  <button
                    type="button"
                    onClick={() => copyUrl(getHelperBaseUrl(), `Copied ${getHelperBaseUrl()}`)}
                    className="inline-flex items-center gap-1.5 rounded-full border border-white/15 bg-white/5 px-3.5 py-2 text-xs font-semibold text-muted transition hover:text-foreground"
                  >
                    {copied ? <Check className="size-3.5 text-emerald-400" /> : <Copy className="size-3.5" />}
                    {getHelperBaseUrl()}
                  </button>
                </div>
              </div>
            ) : companion.installed ? (
              companion.isOutdated ? (
                <div className="flex items-center gap-3 rounded-2xl border border-amber-500/30 bg-amber-500/10 p-4 text-left shadow-lg shadow-amber-950/20">
                  <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-amber-500/20 text-amber-400">
                    <AlertCircle className="size-6 animate-pulse" />
                  </div>
                  <div>
                    <h3 className="text-sm font-bold text-amber-300">
                      Update Available (v{companion.version || '1.0.0'} → v{LATEST_EXTENSION_VERSION})
                    </h3>
                    <p className="text-xs text-amber-200/80">
                      A newer version of the companion is ready with updated CDN rules and streaming fixes. Download the new zip below and click reload in chrome://extensions.
                    </p>
                  </div>
                </div>
              ) : (
                <div className="flex items-center gap-3 rounded-2xl border border-emerald-500/25 bg-emerald-500/10 p-4 text-left shadow-lg shadow-emerald-950/20">
                  <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-emerald-500/20 text-emerald-400">
                    <CheckCircle2 className="size-6" />
                  </div>
                  <div>
                    <h3 className="text-sm font-bold text-emerald-400">
                      Extension Active &amp; Up to Date (v{companion.version || LATEST_EXTENSION_VERSION})
                    </h3>
                    <p className="text-xs text-emerald-300/80">
                      Direct residential CDN connection is fully operational. Streams run directly from original CDNs with zero proxy delay.
                    </p>
                  </div>
                </div>
              )
            ) : (
              <div className="flex items-center gap-3 rounded-2xl border border-white/10 bg-white/[0.04] p-4 text-left shadow-lg shadow-black/40">
                <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-accent/20 text-accent">
                  <AlertCircle className="size-6" />
                </div>
                <div>
                  <h3 className="text-sm font-bold text-foreground">Companion Extension Not Detected</h3>
                  <p className="text-xs text-muted">
                    Download and load the extension below to eliminate buffering and unlock TV series and multi-audio dubs.
                  </p>
                </div>
              </div>
            )}
          </div>

          {!desktop && (
            <>
              <div className="mt-7 flex flex-wrap items-center justify-center gap-4">
                <a
                  href="/zenkai-companion.zip"
                  download="zenkai-companion.zip"
                  className="inline-flex items-center gap-2.5 rounded-full bg-accent px-7 py-3.5 text-sm font-bold text-white shadow-xl shadow-accent/25 transition hover:brightness-110 active:scale-95"
                >
                  <Download className="size-4" /> Download Extension (.ZIP)
                </a>
                <button
                  onClick={() => copyUrl('chrome://extensions', 'Copied "chrome://extensions" to clipboard!')}
                  className="inline-flex items-center gap-2 rounded-full border border-border bg-card/60 px-5 py-3.5 text-xs font-semibold text-muted backdrop-blur transition hover:text-foreground active:scale-95"
                >
                  {copied ? <Check className="size-4 text-emerald-400" /> : <Copy className="size-4" />}
                  Copy chrome://extensions
                </button>
                <Link
                  to="/extension/how-to"
                  className="inline-flex items-center gap-2 rounded-full border border-border bg-card/60 px-5 py-3.5 text-xs font-semibold text-muted backdrop-blur transition hover:text-foreground active:scale-95"
                >
                  <CircleHelp className="size-4" /> How to install
                </Link>
              </div>
              <span className="mt-2.5 block text-[11px] text-muted">
                Version {LATEST_EXTENSION_VERSION} • Size ~43 KB • Compatible with Chrome, Edge, Brave, Opera &amp; Vivaldi
              </span>
            </>
          )}
        </div>

        {/* Desktop Server Matrix + CS3/Stremio/JS Extension Hub + Logs */}
        {desktop && (
          <div className="mt-12 space-y-6">
            <ExtensionHubPanel />

            <div className="rounded-2xl border border-border bg-card/50 p-6 backdrop-blur">
              <h2 className="font-display text-lg font-bold text-foreground">Pre-Installed Servers &amp; Companion Rules</h2>
              <p className="mt-1 text-xs text-muted">
                All direct resolvers run locally inside Windows Desktop and inject required Referer, Origin, Cookie, and CORS rules automatically.
              </p>
              <div className="mt-4 grid gap-3 sm:grid-cols-2">
                {PREINSTALLED_SERVERS.map((srv) => (
                  <div key={srv.name} className="flex items-start gap-3 rounded-xl border border-white/8 bg-black/25 p-3.5">
                    <span className="mt-1 size-2 shrink-0 rounded-full bg-emerald-400" />
                    <div>
                      <div className="text-xs font-bold text-foreground">{srv.name}</div>
                      <div className="mt-0.5 text-[11px] text-muted">{srv.desc}</div>
                    </div>
                  </div>
                ))}
              </div>
            </div>

            <div className="rounded-2xl border border-border bg-card/50 p-6 backdrop-blur">
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <Terminal className="size-4 text-accent" />
                  <h2 className="font-display text-lg font-bold text-foreground">Live Engine Activity Logs</h2>
                </div>
                <button
                  type="button"
                  onClick={handleClearLogs}
                  className="inline-flex items-center gap-1 rounded-full border border-white/10 bg-white/5 px-3 py-1 text-[11px] font-semibold text-muted transition hover:text-foreground"
                >
                  <Trash2 className="size-3" /> Clear
                </button>
              </div>
              <div className="mt-3 max-h-64 overflow-y-auto rounded-xl border border-white/10 bg-[#050608] p-3 font-mono text-[11px] leading-relaxed">
                {logs.length === 0 ? (
                  <div className="text-muted">Engine ready. Stream requests and token events appear here.</div>
                ) : (
                  logs.map((entry) => (
                    <div key={entry.id} className="truncate py-0.5">
                      <span className="text-white/40">[{entry.time}]</span>{' '}
                      <span
                        className={cn(
                          'font-bold',
                          entry.level === 'OK'
                            ? 'text-emerald-400'
                            : entry.level === 'ERR'
                              ? 'text-rose-400'
                              : entry.level === 'WARN'
                                ? 'text-amber-300'
                                : 'text-sky-300',
                        )}
                      >
                        [{entry.level}]
                      </span>{' '}
                      <span className="text-white/75">{entry.tag}:</span>{' '}
                      <span className="text-white/60">{entry.message}</span>
                    </div>
                  ))
                )}
              </div>
            </div>
          </div>
        )}

        {/* 3-Step Installation Guide (web-only) */}
        {!desktop && (
          <div className="mt-16">
            <h2 className="text-center font-display text-xl font-bold tracking-tight text-foreground sm:text-2xl">
              Quick 30-Second Setup
            </h2>
            <p className="mt-1 text-center text-xs text-muted">
              No Chrome Web Store account needed. Unpacked Manifest V3 developer extension.
            </p>

            <div className="mt-8 grid gap-4 sm:grid-cols-3">
              <div className="relative rounded-2xl border border-border bg-card/50 p-6 backdrop-blur">
                <span className="inline-block text-xs font-black uppercase tracking-wider text-accent">Step 01</span>
                <h3 className="mt-2 text-base font-bold text-foreground">Download &amp; Extract</h3>
                <p className="mt-2 text-xs leading-relaxed text-muted">
                  Click the download button above to get <code className="rounded bg-white/10 px-1 py-0.5 text-accent">zenkai-companion.zip</code>. Extract it to any folder on your computer.
                </p>
              </div>
              <div className="relative rounded-2xl border border-border bg-card/50 p-6 backdrop-blur">
                <span className="inline-block text-xs font-black uppercase tracking-wider text-accent">Step 02</span>
                <h3 className="mt-2 text-base font-bold text-foreground">Open Extensions</h3>
                <p className="mt-2 text-xs leading-relaxed text-muted">
                  Navigate to <code className="rounded bg-white/10 px-1 py-0.5 text-accent">chrome://extensions</code> in your browser and enable the <strong className="text-foreground">Developer mode</strong> toggle in the top-right corner.
                </p>
              </div>
              <div className="relative rounded-2xl border border-border bg-card/50 p-6 backdrop-blur">
                <span className="inline-block text-xs font-black uppercase tracking-wider text-accent">Step 03</span>
                <h3 className="mt-2 text-base font-bold text-foreground">Load Unpacked</h3>
                <p className="mt-2 text-xs leading-relaxed text-muted">
                  Click <strong className="text-foreground">&quot;Load unpacked&quot;</strong> and select the extracted folder. Return to Zenkai Web and enjoy instant direct streaming!
                </p>
              </div>
            </div>
          </div>
        )}

        {/* Technical Highlights */}
        <div className="mt-16">
          <h2 className="text-center font-display text-xl font-bold tracking-tight text-foreground sm:text-2xl">
            {desktop ? 'How Zenkai Windows Engine Works' : 'Why Use Zenkai Companion?'}
          </h2>

          <div className="mt-8 grid gap-4 sm:grid-cols-2">
            <div className="flex gap-4 rounded-2xl border border-border bg-card/30 p-5">
              <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-accent/10 text-accent">
                <Zap className="size-5" />
              </div>
              <div>
                <h4 className="text-sm font-bold text-foreground">Zero Cloud Proxy Bottlenecks</h4>
                <p className="mt-1 text-xs leading-relaxed text-muted">
                  Resolves anime, movies, subtitles, and regional streams directly from your machine without overseas worker rate limits.
                </p>
              </div>
            </div>

            <div className="flex gap-4 rounded-2xl border border-border bg-card/30 p-5">
              <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-accent/10 text-accent">
                <Layers className="size-5" />
              </div>
              <div>
                <h4 className="text-sm font-bold text-foreground">Unlocks All Direct &amp; Regional Servers</h4>
                <p className="mt-1 text-xs leading-relaxed text-muted">
                  Rewrites required CDN Referer/Origin headers for MovieBox, BCDNXW, MegaPlay, Vidstream, FlixCloud, ACDN, and AnimeSalt automatically.
                </p>
              </div>
            </div>

            <div className="flex gap-4 rounded-2xl border border-border bg-card/30 p-5">
              <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-accent/10 text-accent">
                <Shield className="size-5" />
              </div>
              <div>
                <h4 className="text-sm font-bold text-foreground">Bypasses HTTP 428 / 429 &amp; CORS Blocks</h4>
                <p className="mt-1 text-xs leading-relaxed text-muted">
                  Injects trusted media headers in Electron&apos;s Chromium session and handles HTTP 206 byte-range seeking and HLS rewriting locally.
                </p>
              </div>
            </div>

            <div className="flex gap-4 rounded-2xl border border-border bg-card/30 p-5">
              <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-accent/10 text-accent">
                <Lock className="size-5" />
              </div>
              <div>
                <h4 className="text-sm font-bold text-foreground">100% Local Loopback Isolation</h4>
                <p className="mt-1 text-xs leading-relaxed text-muted">
                  Binds strictly to local loopback with SSRF private-network protection on every proxy target.
                </p>
              </div>
            </div>
          </div>
        </div>
      </main>
    </div>
  )
}
