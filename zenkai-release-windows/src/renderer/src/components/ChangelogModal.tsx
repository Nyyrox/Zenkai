import { useEffect, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { ArrowDownToLine, CheckCircle2, ExternalLink, FileText, Globe, Monitor, RefreshCw, Sparkles, X } from 'lucide-react'
import { formatBytes, LATEST_URL, WINDOWS_RELEASES_URL } from '../lib/app'
import { hasSeenLatestRelease, markReleaseSeen, onChangelogToggle, useRelease } from '../lib/changelog'
import type { IpcEvents } from '../../../shared/ipc-contract'

type UpdaterState = IpcEvents['updater:status']

/** Windows Version & Auto-Extractor modal (replaces legacy "What's new" release-notes popup). */
export function ChangelogModal() {
  const [open, setOpen] = useState(false)
  const [tab, setTab] = useState<'info' | 'changelogs'>('info')
  const [updaterStatus, setUpdaterStatus] = useState<UpdaterState>({ status: 'idle' })
  const [checking, setChecking] = useState(false)
  const [busyAction, setBusyAction] = useState(false)
  const { release: r, history, ready, appVersion, refresh } = useRelease()

  const isElectron = typeof window !== 'undefined' && Boolean(window.zenkai?.app)

  useEffect(() => {
    if (!ready || hasSeenLatestRelease(r.version)) return
    const t = window.setTimeout(() => {
      try {
        sessionStorage.setItem('zk:notes-shown', '1') // ApiIntro waits for a later visit
      } catch {}
      setOpen(true)
    }, 750)
    return () => window.clearTimeout(t)
  }, [ready, r.version])

  useEffect(() => onChangelogToggle(setOpen), [])

  useEffect(() => {
    if (!isElectron || !window.zenkai?.app?.onStatus) return
    return window.zenkai.app.onStatus((s) => {
      setUpdaterStatus(s)
      if (s.status === 'downloaded' || s.status === 'error' || s.status === 'not-available') {
        setBusyAction(false)
      }
    })
  }, [isElectron])

  const close = () => (markReleaseSeen(r.version), setOpen(false))

  useEffect(() => {
    if (!open) return
    const prev = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    const key = (e: KeyboardEvent) => e.key === 'Escape' && close()
    window.addEventListener('keydown', key)
    return () => {
      document.body.style.overflow = prev
      window.removeEventListener('keydown', key)
    }
  }, [open, r.version])

  const handleCheckAndExtract = async () => {
    if (!window.zenkai?.app || checking) return
    setChecking(true)
    refresh()
    try {
      const res = await window.zenkai.app.checkUpdate()
      if (res?.updateAvailable && res.version) {
        setUpdaterStatus({
          status: 'available',
          version: res.version,
          notes: res.notes,
          releaseDate: res.releaseDate,
          releaseUrl: res.releaseUrl,
          currentVersion: appVersion,
        })
      } else {
        setUpdaterStatus({ status: 'not-available', version: r.version, currentVersion: appVersion })
      }
    } catch {
      setUpdaterStatus({ status: 'error', error: 'Unable to check Windows updates right now.' })
    } finally {
      setChecking(false)
    }
  }

  const handleAutoDownload = async () => {
    if (!window.zenkai?.app || busyAction) return
    setBusyAction(true)
    try {
      const res = await window.zenkai.app.startUpdateDownload()
      if (!res.success && res.message) {
        setUpdaterStatus({ status: 'error', error: res.message })
        setBusyAction(false)
      }
    } catch {
      setBusyAction(false)
    }
  }

  const handleInstallAndExtract = async () => {
    if (!window.zenkai?.app || busyAction) return
    setBusyAction(true)
    try {
      await window.zenkai.app.installUpdate()
    } catch {
      setBusyAction(false)
    }
  }

  const latestSize = r.downloadSize > 0 ? formatBytes(r.downloadSize) : ''
  const updateVer = updaterStatus.version || r.version
  const isNewAvailable =
    updaterStatus.status === 'available' ||
    (r.version && appVersion && r.version !== appVersion && !appVersion.includes('electron'))

  return (
    <AnimatePresence>
      {open && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.15 }}
          onClick={close}
          className="fixed inset-0 z-[120] grid place-items-center overflow-y-auto bg-black/80 p-4"
        >
          <motion.div
            initial={{ y: 10 }}
            animate={{ y: 0 }}
            transition={{ duration: 0.18, ease: 'easeOut' }}
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-labelledby="changelog-title"
            className="relative my-auto w-full max-w-lg rounded-2xl border border-white/10 bg-black p-6 text-white sm:p-7"
          >
            <button type="button" onClick={close} aria-label="Close" className="absolute right-4 top-4 text-white/50 transition-colors hover:text-white">
              <X className="size-5" />
            </button>

            <div className="flex flex-wrap items-center gap-2 pr-6">
              <p className="inline-flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-[0.2em] text-accent">
                <Monitor className="size-3.5" />
                Windows Version · v{r.version}
              </p>
              {r.releaseDate && <span className="text-[11px] text-white/40">· {r.releaseDate}</span>}
            </div>

            <h2 id="changelog-title" className="mt-2.5 pr-6 text-xl font-bold tracking-tight">
              {r.title || `Zenkai Windows v${r.version}`}
            </h2>
            {r.tagline && <p className="mt-1.5 text-sm leading-relaxed text-white/60">{r.tagline}</p>}

            {/* Live Windows version & Auto App Extractor status strip */}
            <div className="mt-4 rounded-xl border border-white/10 bg-white/[0.04] p-3.5 text-xs">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-white/60">
                  Installed: <span className="font-mono font-semibold text-white">v{appVersion}</span>
                  {' · '}Latest: <span className="font-mono font-semibold text-accent">v{r.version}</span>
                </span>
                {latestSize && <span className="font-mono text-white/50">{latestSize}</span>}
              </div>

              {updaterStatus.status === 'downloading' && (
                <div className="mt-2.5 space-y-1.5">
                  <div className="flex items-center justify-between text-[11px] text-white/80">
                    <span>Downloading &amp; verifying v{updateVer}...</span>
                    <span className="font-mono text-accent">{Math.round(updaterStatus.progress ?? 0)}%</span>
                  </div>
                  <div className="h-1.5 w-full overflow-hidden rounded-full bg-white/10">
                    <div className="h-full rounded-full bg-accent transition-all duration-300" style={{ width: `${updaterStatus.progress ?? 0}%` }} />
                  </div>
                </div>
              )}

              {updaterStatus.status === 'downloaded' && (
                <button
                  type="button"
                  onClick={handleInstallAndExtract}
                  disabled={busyAction}
                  className="mt-2.5 flex w-full items-center justify-center gap-1.5 rounded-lg bg-emerald-500 px-3 py-2 font-bold text-black transition hover:bg-emerald-400 active:scale-[0.99]"
                >
                  <CheckCircle2 className="size-3.5" />
                  Auto-Extract &amp; Restart (v{updateVer})
                </button>
              )}

              {updaterStatus.status === 'error' && updaterStatus.error && (
                <p className="mt-2 text-[11px] text-red-400">{updaterStatus.error}</p>
              )}

              {updaterStatus.status !== 'downloading' && updaterStatus.status !== 'downloaded' && (
                <div className="mt-2.5 flex flex-wrap gap-2">
                  {isElectron && isNewAvailable && (
                    <button
                      type="button"
                      onClick={handleAutoDownload}
                      disabled={busyAction}
                      className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-lg bg-accent px-3 py-2 font-bold text-accent-fg transition hover:brightness-110 active:scale-[0.99] disabled:opacity-60"
                    >
                      <Sparkles className="size-3.5" />
                      {busyAction ? 'Starting Extractor...' : `Auto-Extract Update v${updateVer}`}
                    </button>
                  )}
                  {isElectron && (
                    <button
                      type="button"
                      onClick={handleCheckAndExtract}
                      disabled={checking}
                      className="inline-flex items-center justify-center gap-1.5 rounded-lg border border-white/15 bg-white/5 px-3 py-2 font-semibold text-white/85 transition hover:bg-white/10 disabled:opacity-50"
                    >
                      <RefreshCw className={`size-3.5 ${checking ? 'animate-spin' : ''}`} />
                      {checking ? 'Checking...' : 'Check Windows Release'}
                    </button>
                  )}
                </div>
              )}
            </div>

            {/* Mode tabs: Release Info vs View Changelogs */}
            <div role="tablist" aria-label="Windows release views" className="mt-4 grid grid-cols-2 gap-1 rounded-xl border border-white/10 bg-white/[0.03] p-1 text-xs">
              <button
                type="button"
                role="tab"
                aria-selected={tab === 'info'}
                onClick={() => setTab('info')}
                className={`flex items-center justify-center gap-1.5 rounded-lg py-1.5 font-semibold transition ${tab === 'info' ? 'bg-white text-black' : 'text-white/60 hover:text-white'}`}
              >
                <Monitor className="size-3.5" />
                Release Info
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={tab === 'changelogs'}
                onClick={() => setTab('changelogs')}
                className={`flex items-center justify-center gap-1.5 rounded-lg py-1.5 font-semibold transition ${tab === 'changelogs' ? 'bg-white text-black' : 'text-white/60 hover:text-white'}`}
              >
                <FileText className="size-3.5" />
                View Changelogs ({history.length})
              </button>
            </div>

            {tab === 'info' ? (
              <ul className="mt-4 max-h-[34vh] divide-y divide-white/10 overflow-y-auto border-y border-white/10">
                {r.highlights.map((h, i) => (
                  <li key={h.title} className="flex gap-3.5 py-3">
                    <span className="pt-0.5 font-mono text-xs text-white/30">{String(i + 1).padStart(2, '0')}</span>
                    <div className="min-w-0">
                      <h3 className="text-sm font-semibold">
                        {h.title}
                        {h.badge && <span className="ml-1.5 text-[10px] font-medium uppercase tracking-wider text-white/40">{h.badge}</span>}
                      </h3>
                      {h.description && <p className="mt-0.5 text-xs leading-relaxed text-white/55">{h.description}</p>}
                    </div>
                  </li>
                ))}
              </ul>
            ) : (
              <div className="mt-4 max-h-[34vh] space-y-2.5 overflow-y-auto border-y border-white/10 py-3">
                {history.map((item) => (
                  <div key={item.tag} className="rounded-xl border border-white/10 bg-white/[0.03] p-3">
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-mono text-xs font-bold text-accent">v{item.version}</span>
                      <span className="text-[11px] text-white/45">{item.releaseDate || item.tag}</span>
                    </div>
                    <p className="mt-1 text-xs font-semibold text-white">{item.title}</p>
                    {item.highlights.slice(0, 4).map((hl) => (
                      <p key={hl.title} className="mt-1 text-[11px] leading-snug text-white/60">
                        • <strong className="text-white/85">{hl.title}</strong>
                        {hl.description ? ` — ${hl.description}` : ''}
                      </p>
                    ))}
                    <div className="mt-2 flex flex-wrap gap-3 text-[11px] font-semibold">
                      {item.downloadUrl && (
                        <a href={item.downloadUrl} target="_blank" rel="noreferrer" className="text-accent hover:underline">
                          Download .exe ↗
                        </a>
                      )}
                      <a href={item.githubUrl} target="_blank" rel="noreferrer" className="text-white/60 hover:text-white">
                        GitHub Changelog ↗
                      </a>
                    </div>
                  </div>
                ))}
              </div>
            )}

            {/* Direct Download, Download via Web & APK options */}
            <div className="mt-4 grid grid-cols-2 gap-2 text-xs font-semibold">
              <a
                href={r.downloadUrl || WINDOWS_RELEASES_URL}
                target="_blank"
                rel="noreferrer"
                className="flex items-center justify-center gap-1.5 rounded-full border border-white/15 bg-white/10 px-3 py-2.5 text-white transition hover:bg-white/20"
              >
                <ArrowDownToLine className="size-3.5" />
                Download .exe
              </a>
              <a
                href={r.webUrl || WINDOWS_RELEASES_URL}
                target="_blank"
                rel="noreferrer"
                className="flex items-center justify-center gap-1.5 rounded-full border border-white/15 bg-white/5 px-3 py-2.5 text-white/85 transition hover:bg-white/15"
              >
                <Globe className="size-3.5" />
                Download via Web
              </a>
            </div>

            <button
              type="button"
              onClick={close}
              className="mt-3 w-full rounded-full bg-white py-3 text-sm font-semibold text-black transition-colors hover:bg-accent hover:text-white active:scale-[0.99]"
            >
              Continue
            </button>

            <div className="mt-3 flex flex-wrap items-center justify-between gap-2 text-[11px] text-white/45">
              <a href={LATEST_URL} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 hover:text-white">
                Android APK <ExternalLink className="size-3" />
              </a>
              <a href={r.creditRepoUrl} target="_blank" rel="noreferrer" className="hover:text-white">
                Credit: {r.creditRepo} ↗
              </a>
            </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  )
}
