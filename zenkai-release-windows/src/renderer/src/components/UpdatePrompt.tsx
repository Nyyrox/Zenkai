import { useCallback, useEffect, useRef, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { ArrowDownToLine, CheckCircle2, RefreshCw, X, Zap, AlertCircle, ExternalLink, FileText } from 'lucide-react'
import { WINDOWS_RELEASES_URL } from '../lib/app'
import { openChangelog } from '../lib/changelog'
import {
  formatReleaseDate,
  persistDismissedVersion,
  readDismissedVersion,
  shouldShowUpdateNotice,
  summarizeReleaseNotes,
} from '../lib/updateNotice'
import type { IpcEvents } from '../../../shared/ipc-contract'

const RELEASES_URL = WINDOWS_RELEASES_URL

export function UpdatePrompt() {
  const [status, setStatus] = useState<IpcEvents['updater:status']>({ status: 'idle' })
  const [dismissedVersion, setDismissedVersion] = useState<string | null>(() => {
    try {
      return readDismissedVersion(window.localStorage)
    } catch {
      // localStorage can be blocked on unusual origins; dismissal is then session-only
      return null
    }
  })
  const [installing, setInstalling] = useState(false)
  const [downloadRequested, setDownloadRequested] = useState(false)
  const statusRef = useRef<IpcEvents['updater:status']>({ status: 'idle' })
  statusRef.current = status

  useEffect(() => {
    if (typeof window === 'undefined' || !window.zenkai?.app) return

    // 1. Listen for background & IPC updater status events. Repeated events for the
    //    same version never re-open a popup the user already dismissed with "Later",
    //    and 'available' cannot clobber an in-progress download state.
    const unbind = window.zenkai.app.onStatus((s) => {
      setStatus((prev) => {
        if (s.status === 'available' && prev.status === 'downloading') return prev
        return s
      })
    })

    // 2. Proactively check GitHub releases on launch (mirrors the main-process check).
    //    Suppressed in E2E runs so controlled status fixtures are deterministic.
    if (!window.zenkai.app.flags?.disableStartupUpdateCheck) {
      void window.zenkai.app
        .checkUpdate()
        .then((res) => {
          if (res?.updateAvailable && res.version) {
            setStatus((prev) => ({
              ...prev,
              status: 'available',
              version: res.version,
              notes: res.notes,
              releaseDate: res.releaseDate,
              releaseUrl: res.releaseUrl,
            }))
          }
        })
        .catch(() => {})
    }

    return () => {
      unbind?.()
    }
  }, [])

  const handleLater = useCallback(() => {
    const version = statusRef.current.version ?? null
    setDismissedVersion(version)
    try {
      persistDismissedVersion(version, window.localStorage)
    } catch {
      // storage unavailable — dismissal is session-only
    }
  }, [])

  const handleDismissError = useCallback(() => {
    // Error cards are transient; dismissal is not persisted across versions.
    setStatus({ status: 'idle' })
  }, [])

  const handleRetry = useCallback(async () => {
    if (!window.zenkai?.app) return
    setStatus({ status: 'checking' })
    try {
      const res = await window.zenkai.app.checkUpdate()
      if (res?.updateAvailable && res.version) {
        setStatus({
          status: 'available',
          version: res.version,
          notes: res.notes,
          releaseDate: res.releaseDate,
          releaseUrl: res.releaseUrl,
        })
      } else {
        setStatus({ status: 'not-available' })
      }
    } catch {
      setStatus({ status: 'error', error: 'Update check failed. Please try again later.' })
    }
  }, [])

  // Only statuses with content render; checking/verifying used to leave an empty card on screen.
  const visible = shouldShowUpdateNotice(status, dismissedVersion)

  if (!visible) {
    return null
  }

  const handleDownload = async () => {
    if (!window.zenkai?.app || downloadRequested) return
    // The main process also serializes downloads; this guard prevents double-clicks
    // from stacking renderer-side requests while the first is still in flight.
    setDownloadRequested(true)
    try {
      await window.zenkai.app.startUpdateDownload()
    } catch {
      // failure surfaces via updater:status
    } finally {
      setDownloadRequested(false)
    }
  }

  const handleInstall = async () => {
    if (!window.zenkai?.app || installing) return
    setInstalling(true)
    try {
      await window.zenkai.app.installUpdate()
    } catch {
      setInstalling(false)
    }
  }

  const handleReleaseNotes = () => {
    const url = status.releaseUrl || RELEASES_URL
    // Routed through the main-process window-open handler (https-only, openExternal).
    window.open(url, '_blank', 'noopener')
  }

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'Escape') {
      if (status.status === 'available') handleLater()
      else if (status.status === 'error') handleDismissError()
    }
  }

  const summary = summarizeReleaseNotes(status.notes)
  const releasedOn = formatReleaseDate(status.releaseDate)
  const installedVersion = status.currentVersion

  return (
    <AnimatePresence>
      <motion.aside
        initial={{ opacity: 0, y: 32, scale: 0.95 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        exit={{ opacity: 0, y: 24, scale: 0.95 }}
        transition={{ type: 'spring', stiffness: 350, damping: 28 }}
        className="fixed bottom-6 right-6 z-50 flex w-[340px] max-w-[calc(100vw-3rem)] flex-col gap-3 rounded-2xl border border-white/10 bg-card/95 p-4 text-foreground shadow-2xl shadow-black/60 backdrop-blur-2xl ring-1 ring-white/10"
        role="region"
        aria-label="Application Update Notification"
        aria-live="polite"
        onKeyDown={handleKeyDown}
      >
        {status.status === 'available' && (
          <>
            <div className="flex items-start gap-3">
              <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-accent/20 text-accent ring-1 ring-accent/30">
                <Zap className="size-5" />
              </div>
              <div className="min-w-0 flex-1">
                <div className="flex items-center justify-between">
                  <h4 className="font-display text-sm font-bold tracking-tight">Update Available</h4>
                  <button
                    type="button"
                    onClick={handleLater}
                    className="grid size-6 place-items-center rounded-lg text-muted transition hover:bg-white/10 hover:text-foreground active:scale-95"
                    aria-label="Dismiss this update notification"
                  >
                    <X className="size-4" />
                  </button>
                </div>
                <p className="mt-0.5 text-xs text-muted">
                  Installed: <span className="font-mono text-foreground">v{installedVersion || '—'}</span>
                  {' · '}Available:{' '}
                  <span className="font-mono font-semibold text-accent">v{status.version}</span>
                </p>
                {releasedOn && <p className="mt-0.5 text-[11px] text-muted">Released {releasedOn}</p>}
              </div>
            </div>

            {summary.length > 0 && (
              <div className="rounded-xl border border-border/60 bg-white/[0.03] px-3 py-2">
                <p className="text-[10px] font-bold uppercase tracking-wider text-muted">What's new</p>
                <ul className="mt-1 space-y-0.5">
                  {summary.map((line, i) => (
                    <li key={i} className="line-clamp-2 text-[11px] leading-snug text-muted">
                      • {line}
                    </li>
                  ))}
                </ul>
              </div>
            )}

            <div className="mt-1 flex gap-2">
              <button
                type="button"
                onClick={handleDownload}
                disabled={downloadRequested}
                className="flex flex-1 items-center justify-center gap-1.5 rounded-xl bg-accent px-3 py-2 text-xs font-bold text-accent-fg shadow-lg shadow-accent/20 transition-transform hover:brightness-110 active:scale-95 disabled:opacity-60"
              >
                <ArrowDownToLine className="size-3.5" />
                <span>{downloadRequested ? 'Starting…' : 'Update Now'}</span>
              </button>
              <button
                type="button"
                onClick={handleLater}
                className="rounded-xl border border-border bg-white/[0.04] px-3 py-2 text-xs font-semibold text-muted transition hover:bg-white/[0.08] hover:text-foreground active:scale-95"
              >
                Later
              </button>
            </div>
            <div className="flex gap-2">
              <button
                type="button"
                onClick={openChangelog}
                className="flex flex-1 items-center justify-center gap-1.5 rounded-xl px-2.5 py-1.5 text-[11px] font-semibold text-muted transition hover:bg-white/[0.06] hover:text-foreground active:scale-95"
              >
                <FileText className="size-3" />
                <span>View Changelogs</span>
              </button>
              <button
                type="button"
                onClick={handleReleaseNotes}
                className="flex flex-1 items-center justify-center gap-1.5 rounded-xl px-2.5 py-1.5 text-[11px] font-semibold text-muted transition hover:bg-white/[0.06] hover:text-foreground active:scale-95"
              >
                <ExternalLink className="size-3" />
                <span>Download via Web</span>
              </button>
            </div>
          </>
        )}

        {status.status === 'downloading' && (
          <div className="space-y-2.5">
            <div className="flex items-center justify-between text-xs font-semibold">
              <span className="flex items-center gap-2">
                <RefreshCw className="size-3.5 animate-spin text-accent" />
                Pulling Update v{status.version || ''}...
              </span>
              <span className="font-mono text-accent">{status.progress ?? 0}%</span>
            </div>
            <div
              className="h-2 w-full overflow-hidden rounded-full bg-border/60"
              role="progressbar"
              aria-valuenow={Math.round(status.progress ?? 0)}
              aria-valuemin={0}
              aria-valuemax={100}
              aria-label="Update download progress"
            >
              <div
                className="h-full rounded-full bg-accent transition-all duration-300"
                style={{ width: `${status.progress ?? 0}%` }}
              />
            </div>
            <p className="text-[11px] text-muted">Downloading release assets in the background.</p>
          </div>
        )}

        {status.status === 'downloaded' && (
          <>
            <div className="flex items-start gap-3">
              <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-emerald-500/20 text-emerald-400 ring-1 ring-emerald-500/30">
                <CheckCircle2 className="size-5" />
              </div>
              <div className="min-w-0 flex-1">
                <div className="flex items-center justify-between">
                  <h4 className="font-display text-sm font-bold text-foreground">Update Ready</h4>
                  <button
                    type="button"
                    onClick={handleDismissError}
                    className="grid size-6 place-items-center rounded-lg text-muted transition hover:bg-white/10 hover:text-foreground active:scale-95"
                    aria-label="Dismiss"
                  >
                    <X className="size-4" />
                  </button>
                </div>
                <p className="mt-0.5 text-xs text-muted">
                  Version <span className="font-semibold text-foreground">v{status.version}</span> downloaded and
                  verified. Restart to apply.
                </p>
              </div>
            </div>

            <button
              type="button"
              onClick={handleInstall}
              disabled={installing}
              className="mt-1 flex w-full items-center justify-center gap-1.5 rounded-xl bg-emerald-500 px-3 py-2 text-xs font-bold text-black shadow-lg shadow-emerald-500/20 transition hover:bg-emerald-400 active:scale-95 disabled:opacity-50"
            >
              <RefreshCw className={`size-3.5 ${installing ? 'animate-spin' : ''}`} />
              <span>{installing ? 'Restarting...' : 'Restart & Apply Update'}</span>
            </button>
          </>
        )}

        {status.status === 'error' && (
          <div className="flex items-start gap-2.5">
            <AlertCircle className="mt-0.5 size-4 shrink-0 text-red-400" />
            <div className="min-w-0 flex-1">
              <h5 className="text-xs font-bold text-red-400">Update Check Notice</h5>
              <p className="text-[11px] text-muted">{status.error || 'Failed to pull update'}</p>
              <div className="mt-2 flex gap-2">
                <button
                  type="button"
                  onClick={handleRetry}
                  className="flex items-center gap-1 rounded-lg border border-border bg-white/[0.04] px-2.5 py-1 text-[11px] font-semibold text-foreground transition hover:bg-white/[0.08] active:scale-95"
                >
                  <RefreshCw className="size-3" />
                  <span>Retry</span>
                </button>
                <button
                  type="button"
                  onClick={handleDismissError}
                  className="rounded-lg px-2.5 py-1 text-[11px] font-semibold text-muted transition hover:text-foreground"
                >
                  Dismiss
                </button>
              </div>
            </div>
          </div>
        )}
      </motion.aside>
    </AnimatePresence>
  )
}
