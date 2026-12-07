import { useEffect, useState, useCallback } from 'react'
import { Link } from 'react-router-dom'
import {
  Activity,
  AlertCircle,
  CheckCircle2,
  Cpu,
  Download,
  FolderOpen,
  FolderSearch,
  Laptop,
  RefreshCw,
  Server,
  Shield,
  Sparkles,
} from 'lucide-react'
import type { Settings } from '../../../shared/settings.schema'
import type { IpcEvents } from '../../../shared/ipc-contract'
import type { UnifiedGpuDiagnostics } from '../../../shared/gpu-types'
import { useHelperBridge, refreshHelperToken } from '../lib/helperClient'
import { useCompanion, LATEST_EXTENSION_VERSION } from '../lib/useCompanion'
import { toast } from '../lib/toast'
import { cn } from '../lib/utils'

function formatBytes(bytes: number): string {
  if (bytes <= 0) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB', 'TB']
  const i = Math.min(units.length - 1, Math.floor(Math.log(bytes) / Math.log(1024)))
  return `${(bytes / Math.pow(1024, i)).toFixed(1)} ${units[i]}`
}

function Row({ title, hint, children }: { title: string; hint?: string; children: React.ReactNode }) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-3 border-t border-border/70 py-3.5 first:border-t-0 first:pt-0 last:pb-0">
      <div className="min-w-0">
        <p className="text-sm font-semibold text-foreground">{title}</p>
        {hint && <p className="text-xs text-muted mt-0.5">{hint}</p>}
      </div>
      <div className="shrink-0">{children}</div>
    </div>
  )
}

function Switch({ on, onChange, label }: { on: boolean; onChange: (v: boolean) => void; label: string }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={on}
      aria-label={label}
      onClick={() => onChange(!on)}
      className={cn(
        'relative h-7 w-12 rounded-full border transition',
        on ? 'border-transparent bg-accent' : 'border-border bg-card-2'
      )}
    >
      <span
        className={cn(
          'absolute top-0.5 size-5 rounded-full bg-white shadow transition-all',
          on ? 'left-6' : 'left-0.5'
        )}
      />
    </button>
  )
}

interface LatencyStatus {
  target: string
  label: string
  ms: number | null
  status: 'pending' | 'ok' | 'slow' | 'down'
}

export function DesktopSettingsCard() {
  const [settings, setSettings] = useState<Settings | null>(null)
  const [appVersion, setAppVersion] = useState<string>('')
  const [updaterStatus, setUpdaterStatus] = useState<IpcEvents['updater:status']>({
    status: 'idle',
  })
  const [checkingUpdate, setCheckingUpdate] = useState(false)
  const [downloading, setDownloading] = useState(false)
  const [latencies, setLatencies] = useState<LatencyStatus[]>([
    { target: 'https://graphql.anilist.co', label: 'AniList GraphQL API', ms: null, status: 'pending' },
    { target: 'https://api.github.com', label: 'GitHub Releases API', ms: null, status: 'pending' },
    { target: 'https://api.themoviedb.org/3/configuration', label: 'TMDB Metadata API', ms: null, status: 'pending' },
  ])
  const [probing, setProbing] = useState(false)

  // GPU Architecture & Hardware Diagnostics state
  const [gpuDiag, setGpuDiag] = useState<UnifiedGpuDiagnostics | null>(null)
  const [refreshingGpu, setRefreshingGpu] = useState(false)

  // Built-in Companion & Pre-Installed Local Server state
  const companion = useCompanion()
  const bridge = useHelperBridge()
  const [refreshingToken, setRefreshingToken] = useState(false)

  // Offline download storage usage
  const [storage, setStorage] = useState<{ usedBytes: number; freeBytes: number } | null>(null)
  const [refreshingStorage, setRefreshingStorage] = useState(false)

  const refreshStorage = useCallback(async () => {
    if (!window.zenkai?.downloads?.storage) return
    setRefreshingStorage(true)
    try {
      const s = await window.zenkai.downloads.storage()
      setStorage(s)
    } catch {
      // non-fatal
    } finally {
      setRefreshingStorage(false)
    }
  }, [])

  // 1. Initial Load of settings & version
  useEffect(() => {
    if (typeof window === 'undefined' || !window.zenkai) return

    void window.zenkai.settings.get().then((s) => setSettings(s))
    void window.zenkai.app.version().then((v) => setAppVersion(v))
    void window.zenkai.gpu?.getDiagnostics().then((d: UnifiedGpuDiagnostics) => setGpuDiag(d)).catch(() => {})
    void refreshStorage()

    const unsubscribe = window.zenkai.app.onStatus((status) => {
      setUpdaterStatus(status)
      if (status.status === 'checking') setCheckingUpdate(true)
      else setCheckingUpdate(false)

      if (status.status === 'downloading') setDownloading(true)
      else if (status.status === 'downloaded' || status.status === 'error') setDownloading(false)
    })

    return () => {
      unsubscribe?.()
    }
  }, [])

  const refreshGpuDiagnostics = useCallback(async () => {
    if (!window.zenkai?.gpu?.getDiagnostics) return
    setRefreshingGpu(true)
    try {
      const d = await window.zenkai.gpu.getDiagnostics()
      setGpuDiag(d)
      toast('GPU diagnostics updated')
    } catch {
      toast('Failed to query GPU diagnostics', 'error')
    } finally {
      setRefreshingGpu(false)
    }
  }, [])

  // 2. Settings update helper
  const updateSetting = useCallback(async <K extends keyof Settings>(key: K, value: Settings[K]) => {
    if (!window.zenkai) return
    try {
      const updated = await window.zenkai.settings.set({ [key]: value })
      setSettings(updated)
      toast(`Settings updated`)
      if (key === 'gpuPreference' || key === 'hwDecode') {
        void window.zenkai.gpu?.getDiagnostics().then((d: UnifiedGpuDiagnostics) => setGpuDiag(d)).catch(() => {})
      }
    } catch (err) {
      toast(`Failed to update setting: ${String(err)}`, 'error')
    }
  }, [])

  // 3. Manual update check
  const handleCheckUpdate = async () => {
    if (!window.zenkai || checkingUpdate) return
    setCheckingUpdate(true)
    try {
      const result = await window.zenkai.app.checkUpdate()
      if (result.updateAvailable && result.version) {
        toast(`Update available: v${result.version}`)
      } else {
        toast(`Zenkai Desktop is up to date (v${appVersion})`)
      }
    } catch (err) {
      toast(`Update check failed: ${String(err)}`, 'error')
    } finally {
      setCheckingUpdate(false)
    }
  }

  // 4. Download update
  const handleStartDownload = async () => {
    if (!window.zenkai || downloading) return
    setDownloading(true)
    try {
      const res = await window.zenkai.app.startUpdateDownload()
      if (!res.success && res.message) {
        toast(res.message, 'error')
        setDownloading(false)
      } else {
        toast(`Starting download...`)
      }
    } catch (err) {
      toast(`Failed to start download: ${String(err)}`, 'error')
      setDownloading(false)
    }
  }

  // 5. Install & restart
  const handleInstallUpdate = async () => {
    if (!window.zenkai) return
    try {
      await window.zenkai.app.installUpdate()
    } catch (err) {
      toast(`Install deferred: ${String(err)}`, 'error')
    }
  }

  // 6. Latency diagnostics runner
  const runDiagnostics = async () => {
    setProbing(true)
    const updated: LatencyStatus[] = []

    for (const item of latencies) {
      const t0 = performance.now()
      try {
        const controller = new AbortController()
        const timer = setTimeout(() => controller.abort(), 4000)
        await fetch(item.target, { method: 'HEAD', mode: 'no-cors', signal: controller.signal })
        clearTimeout(timer)
        const ms = Math.round(performance.now() - t0)
        updated.push({
          ...item,
          ms,
          status: ms < 400 ? 'ok' : 'slow',
        })
      } catch {
        updated.push({
          ...item,
          ms: null,
          status: 'down',
        })
      }
    }

    setLatencies(updated)
    setProbing(false)
    toast('Diagnostics completed')
  }

  return (
    <div className="space-y-6">
      {/* 1. Update Manager & Channel */}
      <section className="rounded-3xl border border-border bg-card/60 p-5 sm:p-7 shadow-lg space-y-4">
        <div className="flex items-center justify-between">
          <div>
            <div className="flex items-center gap-2">
              <Laptop className="size-5 text-accent" />
              <h2 className="font-display text-xl font-bold">Desktop &amp; Updates</h2>
            </div>
            <p className="mt-1 text-xs text-muted">
              Manage application releases, update channels, and offline streaming settings.
            </p>
          </div>
          <span className="rounded-full bg-foreground/10 px-3 py-1 font-mono text-xs font-semibold text-foreground">
            v{appVersion || '…'}
          </span>
        </div>

        <Row title="Release Channel" hint="Choose between stable releases and bleeding-edge beta testing">
          <div className="inline-flex gap-1 rounded-full border border-border bg-card/60 p-1">
            {(['stable', 'beta'] as const).map((ch) => {
              const active = (settings?.channel ?? 'stable') === ch
              return (
                <button
                  key={ch}
                  type="button"
                  onClick={() => updateSetting('channel', ch)}
                  aria-pressed={active}
                  className={cn(
                    'h-8 rounded-full px-3.5 text-xs font-bold uppercase transition',
                    active ? 'bg-foreground text-background shadow' : 'text-muted hover:text-foreground'
                  )}
                >
                  {ch}
                </button>
              )
            })}
          </div>
        </Row>

        <Row
          title="Application Updates"
          hint={
            updaterStatus.status === 'downloading'
              ? `Downloading update: ${updaterStatus.progress ?? 0}%`
              : updaterStatus.status === 'downloaded'
                ? `Update v${updaterStatus.version ?? ''} downloaded and ready to apply`
                : 'Check GitHub for newer versions of Zenkai Desktop'
          }
        >
          <div className="flex items-center gap-2">
            {updaterStatus.status === 'downloaded' ? (
              <button
                type="button"
                onClick={handleInstallUpdate}
                className="inline-flex h-9 items-center gap-2 rounded-full bg-accent px-4 text-xs font-bold text-accent-fg shadow-lg shadow-accent/25 transition hover:brightness-110 active:scale-95"
              >
                <Sparkles className="size-3.5" />
                <span>Restart &amp; Install</span>
              </button>
            ) : updaterStatus.status === 'available' ? (
              <button
                type="button"
                onClick={handleStartDownload}
                disabled={downloading}
                className="inline-flex h-9 items-center gap-2 rounded-full bg-accent px-4 text-xs font-bold text-accent-fg shadow-lg shadow-accent/25 transition hover:brightness-110 active:scale-95 disabled:opacity-50"
              >
                <Download className="size-3.5" />
                <span>Download v{updaterStatus.version}</span>
              </button>
            ) : (
              <button
                type="button"
                onClick={handleCheckUpdate}
                disabled={checkingUpdate}
                className="inline-flex h-9 items-center gap-2 rounded-full border border-border bg-card px-4 text-xs font-semibold text-foreground transition hover:border-foreground/40 active:scale-95 disabled:opacity-50"
              >
                <RefreshCw className={cn('size-3.5', checkingUpdate && 'animate-spin')} />
                <span>{checkingUpdate ? 'Checking...' : 'Check for Updates'}</span>
              </button>
            )}
          </div>
        </Row>

        {/* Download Progress Bar if downloading */}
        {updaterStatus.status === 'downloading' && (
          <div className="space-y-1.5 pt-2">
            <div className="flex justify-between text-xs font-mono text-muted">
              <span>Downloading update package</span>
              <span>{updaterStatus.progress ?? 0}%</span>
            </div>
            <div className="h-2 w-full overflow-hidden rounded-full bg-border/40">
              <div
                className="h-full bg-accent transition-all duration-300"
                style={{ width: `${updaterStatus.progress ?? 0}%` }}
              />
            </div>
          </div>
        )}

        {/* Active Playback Invariant Notice */}
        <div className="flex items-start gap-2.5 rounded-2xl border border-accent/20 bg-accent/5 p-3.5 text-xs text-muted">
          <Shield className="size-4 shrink-0 text-accent mt-0.5" />
          <p>
            <strong className="text-foreground font-semibold">Active Playback Protection:</strong> Zenkai Desktop
            automatically suppresses intrusive popups, heavy downloads, and restarts while you are actively watching video.
          </p>
        </div>
      </section>

      {/* 2. Desktop System Integration Preferences */}
      <section className="rounded-3xl border border-border bg-card/60 p-5 sm:p-7 shadow-lg space-y-4">
        <div>
          <h2 className="font-display text-xl font-bold">Native Desktop Integrations</h2>
          <p className="mt-1 text-xs text-muted">Configure hardware acceleration, window behaviors, and Discord presence.</p>
        </div>

        <Row title="Hardware Accelerated Decoding" hint="Uses your GPU for smooth, efficient 1080p and 4K video playback">
          <Switch
            on={settings?.hwDecode ?? true}
            onChange={(v) => updateSetting('hwDecode', v)}
            label="Hardware accelerated decoding"
          />
        </Row>

        <Row
          title="GPU Power &amp; Performance Preference"
          hint="Directs WebGPU neural upscaling and Chromium to prefer high-performance discrete GPUs or power-saving integrated GPUs"
        >
          <div className="inline-flex gap-1 rounded-full border border-border bg-card/60 p-1">
            {(
              [
                { id: 'auto', label: 'Auto' },
                { id: 'high-performance', label: 'High Perf' },
                { id: 'power-saving', label: 'Power Save' },
              ] as const
            ).map((opt) => {
              const active = (settings?.gpuPreference ?? 'auto') === opt.id
              return (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => updateSetting('gpuPreference', opt.id)}
                  aria-pressed={active}
                  className={cn(
                    'h-8 rounded-full px-3 text-xs font-bold transition',
                    active
                      ? 'bg-foreground text-background shadow'
                      : 'text-muted hover:text-foreground'
                  )}
                >
                  {opt.label}
                </button>
              )
            })}
          </div>
        </Row>

        <Row title="Auto-Pause on Minimize / Close" hint="Automatically pauses video playback when the window is hidden">
          <Switch
            on={settings?.pauseOnClose ?? true}
            onChange={(v) => updateSetting('pauseOnClose', v)}
            label="Auto-pause on close"
          />
        </Row>

        <Row title="Discord Rich Presence" hint="Display what anime and episode you are currently watching in Discord">
          <Switch
            on={settings?.rpcEnabled ?? true}
            onChange={(v) => updateSetting('rpcEnabled', v)}
            label="Discord Rich Presence"
          />
        </Row>

        <Row
          title="Download Storage Location"
          hint={settings?.downloadDir ? `Downloads saved to: ${settings.downloadDir}` : 'Default system Downloads folder'}
        >
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={async () => {
                if (!window.zenkai?.settings?.pickDownloadDir) return
                try {
                  const res = await window.zenkai.settings.pickDownloadDir()
                  if (!res.canceled && res.path) {
                    await updateSetting('downloadDir', res.path)
                    await refreshStorage()
                  }
                } catch (err) {
                  toast(`Failed to select folder: ${String(err)}`, 'error')
                }
              }}
              aria-label="Browse download folder"
              className="inline-flex h-8 items-center gap-1.5 rounded-full border border-border bg-card px-3 text-xs font-semibold text-foreground transition hover:border-foreground/40 active:scale-95"
            >
              <FolderSearch className="size-3.5 text-muted" />
              <span>Browse</span>
            </button>
            {settings?.downloadDir && (
              <button
                type="button"
                onClick={() => {
                  if (window.zenkai?.app.openFile) {
                    void window.zenkai.app.openFile(settings.downloadDir)
                  }
                }}
                className="inline-flex h-8 items-center gap-1.5 rounded-full border border-border bg-card px-3 text-xs font-semibold text-foreground transition hover:border-foreground/40 active:scale-95"
              >
                <FolderOpen className="size-3.5 text-muted" />
                <span>Open Folder</span>
              </button>
            )}
          </div>
        </Row>

        <Row
          title="Offline Storage"
          hint={
            storage
              ? `${formatBytes(storage.usedBytes)} used by offline downloads${storage.freeBytes > 0 ? ` · ${formatBytes(storage.freeBytes)} free` : ''}`
              : 'Calculating local download storage usage...'
          }
        >
          <button
            type="button"
            onClick={() => void refreshStorage()}
            disabled={refreshingStorage}
            aria-label="Refresh offline storage"
            className="inline-flex h-8 items-center gap-1.5 rounded-full border border-border bg-card px-3 text-xs font-semibold text-foreground transition hover:border-foreground/40 active:scale-95 disabled:opacity-50"
          >
            <RefreshCw className={cn('size-3.5 text-muted', refreshingStorage && 'animate-spin')} />
            <span>{storage ? formatBytes(storage.usedBytes) : 'Refresh'}</span>
          </button>
        </Row>
      </section>

      {/* 3. Playback Health Center & Diagnostics */}
      <section className="rounded-3xl border border-border bg-card/60 p-5 sm:p-7 shadow-lg space-y-4">
        <div className="flex items-center justify-between">
          <div>
            <div className="flex items-center gap-2">
              <Activity className="size-5 text-accent" />
              <h2 className="font-display text-xl font-bold">Playback Health Center</h2>
            </div>
            <p className="mt-1 text-xs text-muted">
              Live network diagnostics, API connectivity latency, and playback service health.
            </p>
          </div>
          <button
            type="button"
            onClick={runDiagnostics}
            disabled={probing}
            className="inline-flex h-8 items-center gap-1.5 rounded-full border border-border bg-card px-3 text-xs font-semibold text-foreground transition hover:border-foreground/40 active:scale-95 disabled:opacity-50"
          >
            <RefreshCw className={cn('size-3.5', probing && 'animate-spin')} />
            <span>{probing ? 'Probing...' : 'Run Diagnostics'}</span>
          </button>
        </div>

        <div className="space-y-2 pt-1">
          {latencies.map((item) => (
            <div
              key={item.target}
              className="flex items-center justify-between rounded-2xl border border-border/70 bg-card/40 px-4 py-3"
            >
              <div className="min-w-0">
                <p className="text-sm font-medium text-foreground">{item.label}</p>
                <p className="text-xs font-mono text-muted truncate">{item.target}</p>
              </div>
              <div className="flex items-center gap-2 shrink-0">
                {item.status === 'ok' ? (
                  <span className="inline-flex items-center gap-1.5 rounded-full bg-emerald-500/15 px-2.5 py-1 text-xs font-mono font-bold text-emerald-400">
                    <CheckCircle2 className="size-3.5" />
                    <span>{item.ms} ms</span>
                  </span>
                ) : item.status === 'slow' ? (
                  <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-500/15 px-2.5 py-1 text-xs font-mono font-bold text-amber-400">
                    <AlertCircle className="size-3.5" />
                    <span>{item.ms} ms</span>
                  </span>
                ) : item.status === 'down' ? (
                  <span className="inline-flex items-center gap-1.5 rounded-full bg-red-500/15 px-2.5 py-1 text-xs font-mono font-bold text-red-400">
                    <AlertCircle className="size-3.5" />
                    <span>Unreachable</span>
                  </span>
                ) : (
                  <span className="text-xs font-mono text-muted">Untested</span>
                )}
              </div>
            </div>
          ))}
        </div>
      </section>

      {/* 3b. Built-In Companion & Pre-Installed Local Server */}
      <section className="rounded-3xl border border-border bg-card/60 p-5 sm:p-7 shadow-lg space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <div className="flex items-center gap-2">
              <Server className="size-5 text-accent" />
              <h2 className="font-display text-xl font-bold">Pre-Installed Stream Engine &amp; Companion</h2>
              <span className="ml-1 rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-xs font-mono font-bold text-emerald-400 border border-emerald-500/30">
                v{companion.version || LATEST_EXTENSION_VERSION}
              </span>
            </div>
            <p className="mt-1 text-xs text-muted">
              Runs built-in Companion header rules and direct MovieBox, Regional HLS, HDHub4u, MoviesDrive, Bollyflix, RogMovies, MegaPlay, and ACDN resolvers locally on Windows.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              disabled={refreshingToken}
              onClick={async () => {
                setRefreshingToken(true)
                try {
                  const ok = await refreshHelperToken()
                  toast(ok ? 'MovieBox token refreshed.' : 'Token refresh failed.', ok ? 'success' : 'error')
                } finally {
                  setRefreshingToken(false)
                }
              }}
              className="inline-flex h-8 items-center gap-1.5 rounded-full border border-border bg-card px-3 text-xs font-semibold text-foreground transition hover:border-foreground/40 active:scale-95 disabled:opacity-50"
            >
              <RefreshCw className={cn('size-3.5', refreshingToken && 'animate-spin')} />
              <span>Refresh Token</span>
            </button>
            <Link
              to="/extension"
              className="inline-flex h-8 items-center gap-1.5 rounded-full border border-accent/40 bg-accent/15 px-3 text-xs font-semibold text-accent transition hover:bg-accent/25"
            >
              <span>Engine Console</span>
            </Link>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5 text-xs">
          <div className="rounded-xl border border-border/60 bg-card/40 px-3.5 py-2.5">
            <span className="text-muted block">Local Bridge Port</span>
            <span className="font-mono font-bold text-foreground">
              {bridge.connected ? `localhost:${bridge.port} (Online)` : `Port ${bridge.port} (${bridge.checking ? 'Checking' : 'Standby'})`}
            </span>
          </div>
          <div className="rounded-xl border border-border/60 bg-card/40 px-3.5 py-2.5">
            <span className="text-muted block">MovieBox Auth Token</span>
            <span className={cn('font-mono font-bold', bridge.tokenCached ? 'text-emerald-400' : 'text-amber-300')}>
              {bridge.tokenCached ? 'Cached & Ready' : 'Bootstraps on Demand'}
            </span>
          </div>
          <div className="rounded-xl border border-border/60 bg-card/40 px-3.5 py-2.5">
            <span className="text-muted block">Requests Served</span>
            <span className="font-mono font-bold text-foreground">{bridge.requests ?? 0}</span>
          </div>
        </div>
      </section>

      {/* 4. GPU Architecture & Video Enhancement Diagnostics */}
      <section className="rounded-3xl border border-border bg-card/60 p-5 sm:p-7 shadow-lg space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <div className="flex items-center gap-2">
              <Cpu className="size-5 text-accent" />
              <h2 className="font-display text-xl font-bold">Universal GPU Architecture &amp; Decoders</h2>
              {gpuDiag?.webGpuStatus && (
                <span
                  className={cn(
                    'ml-2 rounded-full px-2.5 py-0.5 text-xs font-mono font-bold uppercase tracking-wider',
                    gpuDiag.webGpuStatus === 'AVAILABLE' || gpuDiag.webGpuStatus === 'ACTIVE'
                      ? 'bg-emerald-500/15 text-emerald-400 border border-emerald-500/30'
                      : 'bg-amber-500/15 text-amber-400 border border-amber-500/30'
                  )}
                >
                  WebGPU {gpuDiag.webGpuStatus}
                </span>
              )}
            </div>
            <p className="mt-1 text-xs text-muted">
              Physical GPU discovery, hardware video decode acceleration (VA-API / D3D11 / VideoToolbox), and real-time WebGPU Anime4K neural shaders in CinePlayer.
            </p>
          </div>
          <button
            type="button"
            onClick={refreshGpuDiagnostics}
            disabled={refreshingGpu}
            className="inline-flex h-8 items-center gap-1.5 rounded-full border border-border bg-card px-3 text-xs font-semibold text-foreground transition hover:border-foreground/40 active:scale-95 disabled:opacity-50"
          >
            <RefreshCw className={cn('size-3.5', refreshingGpu && 'animate-spin')} />
            <span>{refreshingGpu ? 'Refreshing...' : 'Refresh GPU State'}</span>
          </button>
        </div>

        {gpuDiag ? (
          <div className="space-y-3 pt-1">
            <div className="rounded-2xl border border-border/70 bg-card/40 p-4 space-y-3 text-xs">
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 pt-1">
                <div>
                  <span className="text-muted block">Graphics Backend</span>
                  <span className="font-mono font-bold text-accent uppercase">
                    {gpuDiag.backend}
                  </span>
                </div>
                <div>
                  <span className="text-muted block">WebGPU Shaders</span>
                  <span
                    className={cn(
                      'font-mono font-bold',
                      gpuDiag.webGpuStatus === 'AVAILABLE' || gpuDiag.webGpuStatus === 'ACTIVE'
                        ? 'text-emerald-400'
                        : 'text-amber-400'
                    )}
                  >
                    {gpuDiag.webGpuStatus}
                  </span>
                </div>
                <div>
                  <span className="text-muted block">Hardware Decoder Target</span>
                  <span
                    className={cn(
                      'font-mono font-bold',
                      gpuDiag.videoDecodeStatus === 'AVAILABLE' || gpuDiag.videoDecodeStatus === 'ACTIVE'
                        ? 'text-emerald-400'
                        : 'text-amber-400'
                    )}
                  >
                    {gpuDiag.activeDecoder || 'FFmpeg (Software)'}
                  </span>
                </div>
                <div>
                  <span className="text-muted block">Routing Preference</span>
                  <span className="font-mono font-medium text-foreground uppercase">
                    {gpuDiag.gpuPreference}
                  </span>
                </div>
              </div>

              {gpuDiag.devices.length > 0 && (
                <div className="space-y-1.5 pt-2 border-t border-border/40">
                  <span className="text-muted block font-medium">Discovered Accelerators:</span>
                  {gpuDiag.devices.map((d) => (
                    <div
                      key={d.id}
                      className="flex items-center justify-between rounded-xl bg-card/60 px-3 py-2 text-[11px]"
                    >
                      <span className="font-medium text-foreground">
                        {d.model} {d.isPrimary && <span className="text-accent ml-1 font-bold">(Primary)</span>}
                      </span>
                      <span className="font-mono text-muted uppercase">
                        {d.type} {d.vramMb ? `· ${d.vramMb}MB` : ''}
                      </span>
                    </div>
                  ))}
                </div>
              )}

              {gpuDiag.details.length > 0 && (
                <div className="pt-2 border-t border-border/40 space-y-1">
                  <span className="text-muted block font-medium">Diagnostic Details:</span>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-1 text-[11px] font-mono text-muted">
                    {gpuDiag.details.map((detail, idx) => (
                      <div key={idx} className="truncate">
                        • {detail}
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>

            <div className="flex items-start gap-2.5 rounded-2xl border border-accent/20 bg-accent/5 p-3.5 text-xs text-muted">
              <Sparkles className="size-4 shrink-0 text-accent mt-0.5" />
              <p>
                <strong className="text-foreground font-semibold">Real-Time CinePlayer Enhancement:</strong> Zenkai
                Desktop executes genuine WebGPU Anime4K GLSL/WGSL shaders directly on your GPU canvas with fail-safe watchdog
                protection during playback.
              </p>
            </div>
          </div>
        ) : (
          <div className="rounded-2xl border border-border/70 bg-card/40 p-4 text-xs text-muted text-center">
            Initializing GPU architecture diagnostics...
          </div>
        )}
      </section>
    </div>
  )
}

