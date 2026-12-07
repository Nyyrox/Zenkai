import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertTriangle,
  CheckCircle2,
  Cpu,
  ExternalLink,
  FilePlus2,
  Globe,
  Loader2,
  Plus,
  Power,
  Puzzle,
  RefreshCw,
  Search,
  Trash2,
} from 'lucide-react'
import { toast } from '../lib/toast'
import { cn } from '../lib/utils'
import {
  addRepo,
  fetchCs3Runtime,
  fetchCuratedRepos,
  fetchInstalledExtensions,
  fetchRepoCatalog,
  fetchRepos,
  installExtension,
  removeRepo,
  syncLiveDomains,
  syncRepos,
  toggleExtension,
  uninstallExtension,
  type Cs3RuntimeStatus,
  type CuratedRepoRecommendation,
  type ExternalRepoPluginEntry,
  type InstalledExtensionPlugin,
  type PluginRepoSource,
} from '../services/extensions'

type HubTab = 'installed' | 'catalog' | 'repos'

function kindBadgeLabel(kind: string): string {
  switch (kind) {
    case 'cs3_plugin':
      return 'CS3 Plugin'
    case 'stremio_addon':
      return 'Stremio Addon'
    case 'js_manga_plugin':
      return 'JS Manga'
    case 'js_novel_plugin':
      return 'JS Novel'
    default:
      return 'JS Provider'
  }
}

export function ExtensionHubPanel() {
  const [tab, setTab] = useState<HubTab>('installed')
  const [runtime, setRuntime] = useState<Cs3RuntimeStatus | null>(null)
  const [curated, setCurated] = useState<CuratedRepoRecommendation[]>([])
  const [repos, setRepos] = useState<PluginRepoSource[]>([])
  const [catalog, setCatalog] = useState<ExternalRepoPluginEntry[]>([])
  const [installed, setInstalled] = useState<InstalledExtensionPlugin[]>([])

  const [loading, setLoading] = useState(true)
  const [pinging, setPinging] = useState(false)
  const [syncingAll, setSyncingAll] = useState(false)
  const [syncingDomains, setSyncingDomains] = useState(false)
  const [repoInput, setRepoInput] = useState('')
  const [addingRepo, setAddingRepo] = useState(false)
  const [directUrl, setDirectUrl] = useState('')
  const [installingUrl, setInstallingUrl] = useState(false)
  const [catalogFilter, setCatalogFilter] = useState('')
  const [busyId, setBusyId] = useState<string | null>(null)

  const refreshAll = useCallback(async () => {
    try {
      const [rt, cur, rps, cat, inst] = await Promise.all([
        fetchCs3Runtime(false).catch(() => null),
        fetchCuratedRepos().catch(() => []),
        fetchRepos().catch(() => []),
        fetchRepoCatalog().catch(() => []),
        fetchInstalledExtensions().catch(() => []),
      ])
      if (rt) setRuntime(rt)
      setCurated(cur)
      setRepos(rps)
      setCatalog(cat)
      setInstalled(inst)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    void refreshAll()
  }, [refreshAll])

  const installedUrls = useMemo(
    () => new Set(installed.map((p) => p.sourceUrl || p.manifestUrl).filter(Boolean)),
    [installed],
  )
  const installedIds = useMemo(
    () => new Set(installed.map((p) => p.id.toLowerCase())),
    [installed],
  )
  const addedRepoUrls = useMemo(
    () => new Set(repos.map((r) => r.url.toLowerCase())),
    [repos],
  )

  const filteredCatalog = useMemo(() => {
    const q = catalogFilter.trim().toLowerCase()
    if (!q) return catalog
    return catalog.filter(
      (entry) =>
        entry.name.toLowerCase().includes(q) ||
        entry.description.toLowerCase().includes(q) ||
        entry.repoName.toLowerCase().includes(q) ||
        entry.lang.toLowerCase().includes(q) ||
        entry.tvTypes.some((t) => t.toLowerCase().includes(q)),
    )
  }, [catalog, catalogFilter])

  const handlePingJvm = async () => {
    setPinging(true)
    try {
      const rt = await fetchCs3Runtime(true)
      setRuntime(rt)
      toast(
        rt.running
          ? `CS3 JVM Host running (${rt.loadedCount} loaded plugins)`
          : rt.reason || 'Java runtime unavailable',
        rt.running ? 'success' : 'error',
      )
    } catch (err) {
      toast(err instanceof Error ? err.message : 'Ping failed', 'error')
    } finally {
      setPinging(false)
    }
  }

  const handleImportLocalFile = async () => {
    if (!window.zenkai?.server?.pickExtensionFile) {
      toast('Local file picker is only available inside Zenkai Desktop.', 'error')
      return
    }
    try {
      const picked = await window.zenkai.server.pickExtensionFile()
      if (!picked || picked.canceled || !picked.path) return
      setBusyId('local-import')
      const res = await installExtension({ localPath: picked.path })
      if (res.installed) setInstalled(res.installed)
      const rt = await fetchCs3Runtime(false).catch(() => null)
      if (rt) setRuntime(rt)
      toast(`Installed ${res.plugin?.name || 'extension'} cleanly.`, 'success')
      setTab('installed')
    } catch (err) {
      toast(err instanceof Error ? err.message : 'Could not install extension file', 'error')
    } finally {
      setBusyId(null)
    }
  }

  const handleDirectInstall = async (e: React.FormEvent) => {
    e.preventDefault()
    const u = directUrl.trim()
    if (!u) return
    setInstallingUrl(true)
    try {
      const res = await installExtension({ url: u })
      if (res.installed) setInstalled(res.installed)
      setDirectUrl('')
      toast(`Installed ${res.plugin?.name || 'extension'}.`, 'success')
      setTab('installed')
    } catch (err) {
      toast(err instanceof Error ? err.message : 'Install failed', 'error')
    } finally {
      setInstallingUrl(false)
    }
  }

  const handleAddRepo = async (value: string, name?: string) => {
    const trimmed = value.trim()
    if (!trimmed) return
    setAddingRepo(true)
    try {
      const res = await addRepo(trimmed, name)
      setRepos(res.repos)
      setCatalog(res.catalog)
      setInstalled(res.installed)
      setRepoInput('')
      toast(
        `Added ${res.repo.name} (${res.repo.discoveredCount} plugins discovered).`,
        'success',
      )
      setTab(res.repo.kind === 'stremio_addon' ? 'installed' : 'catalog')
    } catch (err) {
      toast(err instanceof Error ? err.message : 'Failed to add repository', 'error')
    } finally {
      setAddingRepo(false)
    }
  }

  const handleSyncAll = async () => {
    setSyncingAll(true)
    try {
      const res = await syncRepos()
      setRepos(res.repos)
      setCatalog(res.catalog)
      toast(`Synced ${res.syncedRepos} repositories (${res.entryCount} plugins).`, 'success')
    } catch (err) {
      toast(err instanceof Error ? err.message : 'Sync failed', 'error')
    } finally {
      setSyncingAll(false)
    }
  }

  const handleSyncDomains = async () => {
    setSyncingDomains(true)
    try {
      const res = await syncLiveDomains()
      toast(`Synced ${res.count} live domain overrides.`, 'success')
    } catch (err) {
      toast(err instanceof Error ? err.message : 'Domain sync failed', 'error')
    } finally {
      setSyncingDomains(false)
    }
  }

  const handleInstallCatalogEntry = async (entry: ExternalRepoPluginEntry) => {
    setBusyId(entry.downloadUrl || entry.name)
    try {
      const res = await installExtension({ entry })
      if (res.installed) setInstalled(res.installed)
      const rt = await fetchCs3Runtime(false).catch(() => null)
      if (rt) setRuntime(rt)
      toast(`Installed ${entry.name}`, 'success')
    } catch (err) {
      toast(err instanceof Error ? err.message : `Failed to install ${entry.name}`, 'error')
    } finally {
      setBusyId(null)
    }
  }

  const handleToggle = async (plugin: InstalledExtensionPlugin) => {
    setBusyId(plugin.serverId)
    try {
      const res = await toggleExtension(plugin.serverId, !plugin.enabled)
      setInstalled(res.installed)
      const rt = await fetchCs3Runtime(false).catch(() => null)
      if (rt) setRuntime(rt)
    } catch (err) {
      toast(err instanceof Error ? err.message : 'Toggle failed', 'error')
    } finally {
      setBusyId(null)
    }
  }

  const handleUninstall = async (plugin: InstalledExtensionPlugin) => {
    setBusyId(plugin.serverId)
    try {
      const res = await uninstallExtension(plugin.serverId)
      setInstalled(res.installed)
      const rt = await fetchCs3Runtime(false).catch(() => null)
      if (rt) setRuntime(rt)
      toast(`Removed ${plugin.name}`, 'info')
    } catch (err) {
      toast(err instanceof Error ? err.message : 'Uninstall failed', 'error')
    } finally {
      setBusyId(null)
    }
  }

  const handleRemoveRepo = async (repo: PluginRepoSource) => {
    setBusyId(repo.id)
    try {
      const res = await removeRepo(repo.id)
      setRepos(res.repos)
      setCatalog(res.catalog)
      toast(`Removed repository ${repo.name}`, 'info')
    } catch (err) {
      toast(err instanceof Error ? err.message : 'Could not remove repo', 'error')
    } finally {
      setBusyId(null)
    }
  }

  return (
    <div className="space-y-6">
      {/* CS3 Runtime & Quick Controls */}
      <div className="rounded-2xl border border-border bg-card/60 p-6 backdrop-blur">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="flex items-start gap-3">
            <div className="grid size-11 shrink-0 place-items-center rounded-xl border border-primary/30 bg-primary/15 text-primary">
              <Cpu className="size-5" />
            </div>
            <div>
              <div className="flex flex-wrap items-center gap-2">
                <h2 className="font-display text-lg font-bold text-foreground">
                  CloudStream (.cs3), Stremio &amp; JS Extension Engine
                </h2>
                {runtime && (
                  <span
                    className={cn(
                      'inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-[11px] font-bold',
                      runtime.available
                        ? 'bg-emerald-500/15 text-emerald-300 ring-1 ring-emerald-500/30'
                        : 'bg-amber-500/15 text-amber-300 ring-1 ring-amber-500/30',
                    )}
                  >
                    {runtime.available ? (
                      <>
                        <CheckCircle2 className="size-3" />
                        JVM Ready {runtime.javaVersion ? `(${runtime.javaVersion})` : ''}
                      </>
                    ) : (
                      <>
                        <AlertTriangle className="size-3" />
                        JVM Not Detected
                      </>
                    )}
                  </span>
                )}
              </div>
              <p className="mt-1 text-xs text-muted">
                {runtime?.available
                  ? `Running Android-compat .cs3 bytecode locally inside Desktop (${runtime.loadedCount} active .cs3 plugin${runtime.loadedCount === 1 ? '' : 's'} loaded).`
                  : runtime?.reason ||
                    'Install Java 17+ to execute native CloudStream .cs3 plugins on Windows. Stremio addons & .js plugins run even without Java.'}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={handleImportLocalFile}
              disabled={busyId === 'local-import'}
              className="inline-flex items-center gap-1.5 rounded-full bg-white px-4 py-2 text-xs font-bold text-black transition hover:bg-white/90 disabled:opacity-60"
            >
              {busyId === 'local-import' ? (
                <Loader2 className="size-3.5 animate-spin" />
              ) : (
                <FilePlus2 className="size-3.5" />
              )}
              Import .cs3 / .js
            </button>

            <button
              type="button"
              onClick={handlePingJvm}
              disabled={pinging}
              className="inline-flex items-center gap-1.5 rounded-full border border-white/15 bg-white/5 px-3.5 py-2 text-xs font-semibold text-foreground transition hover:bg-white/10"
            >
              <RefreshCw className={cn('size-3.5', pinging && 'animate-spin')} />
              {runtime?.running ? 'Ping JVM' : 'Start JVM'}
            </button>

            <button
              type="button"
              onClick={handleSyncAll}
              disabled={syncingAll}
              className="inline-flex items-center gap-1.5 rounded-full border border-white/15 bg-white/5 px-3.5 py-2 text-xs font-semibold text-foreground transition hover:bg-white/10"
            >
              <RefreshCw className={cn('size-3.5', syncingAll && 'animate-spin')} />
              Sync Repos
            </button>

            <button
              type="button"
              onClick={handleSyncDomains}
              disabled={syncingDomains}
              className="inline-flex items-center gap-1.5 rounded-full border border-white/15 bg-white/5 px-3.5 py-2 text-xs font-semibold text-foreground transition hover:bg-white/10"
            >
              <Globe className={cn('size-3.5', syncingDomains && 'animate-spin')} />
              Sync Domains
            </button>
          </div>
        </div>

        {/* Add Repository + Direct URL inputs */}
        <div className="mt-5 grid gap-3 sm:grid-cols-2">
          <form
            onSubmit={(e) => {
              e.preventDefault()
              void handleAddRepo(repoInput)
            }}
            className="flex gap-2"
          >
            <input
              value={repoInput}
              onChange={(e) => setRepoInput(e.target.value)}
              placeholder="Repo shortcode (csx, phisher, megarepo, torrentio...) or URL"
              className="min-w-0 flex-1 rounded-xl border border-white/12 bg-black/30 px-3.5 py-2 text-xs text-foreground placeholder:text-muted focus:border-accent/60 focus:outline-none"
            />
            <button
              type="submit"
              disabled={addingRepo || !repoInput.trim()}
              className="inline-flex shrink-0 items-center gap-1 rounded-xl bg-accent px-3.5 py-2 text-xs font-bold text-black hover:opacity-90 disabled:opacity-50"
            >
              {addingRepo ? <Loader2 className="size-3.5 animate-spin" /> : <Plus className="size-3.5" />}
              Add Repo
            </button>
          </form>

          <form onSubmit={handleDirectInstall} className="flex gap-2">
            <input
              value={directUrl}
              onChange={(e) => setDirectUrl(e.target.value)}
              placeholder="Direct .cs3 / .js / Stremio manifest.json URL..."
              className="min-w-0 flex-1 rounded-xl border border-white/12 bg-black/30 px-3.5 py-2 text-xs text-foreground placeholder:text-muted focus:border-accent/60 focus:outline-none"
            />
            <button
              type="submit"
              disabled={installingUrl || !directUrl.trim()}
              className="inline-flex shrink-0 items-center gap-1 rounded-xl border border-white/15 bg-white/10 px-3.5 py-2 text-xs font-bold text-foreground hover:bg-white/15 disabled:opacity-50"
            >
              {installingUrl ? <Loader2 className="size-3.5 animate-spin" /> : <Plus className="size-3.5" />}
              Install URL
            </button>
          </form>
        </div>

        {/* Curated Quick-Add Strip */}
        {curated.length > 0 && (
          <div className="mt-4">
            <p className="mb-2 text-[11px] font-bold uppercase tracking-wider text-muted">
              One-Click Popular Repositories &amp; Stremio Addons
            </p>
            <div className="flex flex-wrap gap-2">
              {curated.map((c) => {
                const already = addedRepoUrls.has(c.url.toLowerCase())
                return (
                  <button
                    key={c.id}
                    type="button"
                    disabled={addingRepo}
                    onClick={() => void handleAddRepo(c.shortcode || c.url, c.name)}
                    title={c.description}
                    className={cn(
                      'inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-medium transition',
                      already
                        ? 'border-emerald-500/35 bg-emerald-500/10 text-emerald-300'
                        : 'border-white/12 bg-black/25 text-foreground hover:border-accent/50 hover:bg-white/10',
                    )}
                  >
                    <span className="rounded bg-white/10 px-1.5 py-0.2 text-[10px] font-bold">
                      {c.badge}
                    </span>
                    {c.name}
                    {already ? (
                      <CheckCircle2 className="size-3 text-emerald-400" />
                    ) : (
                      <Plus className="size-3 text-muted" />
                    )}
                  </button>
                )
              })}
            </div>
          </div>
        )}
      </div>

      {/* Sub-navigation Tabs */}
      <div className="rounded-2xl border border-border bg-card/60 p-6 backdrop-blur">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-border/70 pb-3">
          <div className="flex flex-wrap items-center gap-2">
            {(
              [
                { id: 'installed', label: `Installed (${installed.length})` },
                { id: 'catalog', label: `Repo Plugins (${catalog.length})` },
                { id: 'repos', label: `Repositories (${repos.length})` },
              ] as const
            ).map((t) => (
              <button
                key={t.id}
                type="button"
                onClick={() => setTab(t.id)}
                className={cn(
                  'rounded-full px-4 py-1.5 text-xs font-bold transition',
                  tab === t.id
                    ? 'bg-white text-black'
                    : 'bg-white/5 text-muted hover:bg-white/10 hover:text-foreground',
                )}
              >
                {t.label}
              </button>
            ))}
          </div>

          <Link
            to="/browse?tab=extensions"
            className="inline-flex items-center gap-1.5 rounded-full border border-primary/30 bg-primary/10 px-3.5 py-1.5 text-xs font-semibold text-primary hover:bg-primary/20"
          >
            <Puzzle className="size-3.5" />
            Open Extensions Browser
            <ExternalLink className="size-3" />
          </Link>
        </div>

        {loading ? (
          <div className="flex items-center gap-2 py-8 text-xs text-muted">
            <Loader2 className="size-4 animate-spin text-accent" />
            Loading installed extensions and repositories...
          </div>
        ) : tab === 'installed' ? (
          installed.length === 0 ? (
            <div className="py-10 text-center">
              <Puzzle className="mx-auto size-8 text-muted" />
              <p className="mt-2 text-sm font-semibold text-foreground">
                No external extensions installed yet
              </p>
              <p className="mt-1 text-xs text-muted">
                Import a local `.cs3` / `.js` plugin or click any curated CloudStream repo chip above to browse &amp; install.
              </p>
            </div>
          ) : (
            <div className="mt-4 grid gap-3 sm:grid-cols-2">
              {installed.map((plugin) => (
                <div
                  key={plugin.serverId}
                  className={cn(
                    'flex flex-col justify-between gap-3 rounded-xl border p-4 transition',
                    plugin.enabled
                      ? 'border-white/10 bg-black/30'
                      : 'border-white/5 bg-black/15 opacity-70',
                  )}
                >
                  <div className="flex items-start gap-3">
                    <div className="grid size-10 shrink-0 place-items-center overflow-hidden rounded-xl border border-white/10 bg-white/5">
                      {plugin.iconUrl ? (
                        <img
                          src={plugin.iconUrl}
                          alt={plugin.name}
                          className="h-full w-full object-cover"
                        />
                      ) : (
                        <Puzzle className="size-4 text-accent" />
                      )}
                    </div>
                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-center gap-1.5">
                        <span className="truncate text-sm font-bold text-foreground">
                          {plugin.name}
                        </span>
                        <span className="rounded bg-white/10 px-1.5 py-0.5 text-[10px] font-semibold text-muted">
                          {kindBadgeLabel(plugin.kind)}
                        </span>
                        {plugin.version && (
                          <span className="text-[10px] text-muted">v{plugin.version}</span>
                        )}
                      </div>
                      <p className="mt-1 line-clamp-2 text-xs text-muted">
                        {plugin.description || `Server ID: ${plugin.serverId}`}
                      </p>
                      {plugin.cs3LoadError && (
                        <p className="mt-1.5 rounded-lg bg-rose-500/10 px-2 py-1 text-[11px] text-rose-300">
                          {plugin.cs3LoadError}
                        </p>
                      )}
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center justify-between gap-2 border-t border-white/8 pt-2.5">
                    <div className="flex flex-wrap gap-1">
                      {plugin.types.slice(0, 3).map((t) => (
                        <span
                          key={t}
                          className="rounded-full bg-white/5 px-2 py-0.5 text-[10px] text-muted"
                        >
                          {t}
                        </span>
                      ))}
                    </div>

                    <div className="flex items-center gap-1.5">
                      {plugin.enabled && (
                        <Link
                          to={`/browse?tab=extensions&source=${encodeURIComponent(plugin.serverId)}`}
                          className="rounded-full bg-white/10 px-3 py-1 text-[11px] font-semibold text-foreground hover:bg-white/15"
                        >
                          Browse
                        </Link>
                      )}
                      <button
                        type="button"
                        disabled={busyId === plugin.serverId}
                        onClick={() => void handleToggle(plugin)}
                        className={cn(
                          'inline-flex items-center gap-1 rounded-full px-2.5 py-1 text-[11px] font-semibold transition',
                          plugin.enabled
                            ? 'bg-emerald-500/15 text-emerald-300 hover:bg-emerald-500/25'
                            : 'bg-white/10 text-muted hover:text-foreground',
                        )}
                      >
                        <Power className="size-3" />
                        {plugin.enabled ? 'Enabled' : 'Disabled'}
                      </button>
                      <button
                        type="button"
                        disabled={busyId === plugin.serverId}
                        onClick={() => void handleUninstall(plugin)}
                        aria-label={`Uninstall ${plugin.name}`}
                        className="rounded-full p-1.5 text-muted hover:bg-rose-500/15 hover:text-rose-400"
                      >
                        <Trash2 className="size-3.5" />
                      </button>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )
        ) : tab === 'catalog' ? (
          <div>
            <div className="mt-4 flex items-center gap-2 rounded-xl border border-white/10 bg-black/30 px-3 py-2">
              <Search className="size-4 text-muted" />
              <input
                value={catalogFilter}
                onChange={(e) => setCatalogFilter(e.target.value)}
                placeholder="Filter discovered .cs3 / Stremio / JS plugins by name, repo, language, or category..."
                className="flex-1 bg-transparent text-xs text-foreground placeholder:text-muted focus:outline-none"
              />
              <span className="text-[11px] text-muted">{filteredCatalog.length}</span>
            </div>

            {filteredCatalog.length === 0 ? (
              <div className="py-10 text-center text-xs text-muted">
                {catalog.length === 0
                  ? 'Add a repository above or click "Sync Repos" to discover CloudStream plugins.'
                  : 'No plugins matched your filter.'}
              </div>
            ) : (
              <div className="mt-4 grid gap-3 sm:grid-cols-2">
                {filteredCatalog.slice(0, 80).map((entry, idx) => {
                  const isInstalled =
                    installedUrls.has(entry.downloadUrl) ||
                    installedIds.has(entry.internalName.toLowerCase()) ||
                    installedIds.has(entry.name.toLowerCase())
                  const key = `${entry.internalName || entry.name}-${idx}`
                  const isBusy = busyId === (entry.downloadUrl || entry.name)
                  return (
                    <div
                      key={key}
                      className="flex items-start justify-between gap-3 rounded-xl border border-white/10 bg-black/25 p-3.5"
                    >
                      <div className="flex min-w-0 items-start gap-3">
                        <div className="grid size-9 shrink-0 place-items-center overflow-hidden rounded-lg bg-white/5">
                          {entry.iconUrl ? (
                            <img
                              src={entry.iconUrl}
                              alt={entry.name}
                              loading="lazy"
                              className="h-full w-full object-cover"
                            />
                          ) : (
                            <Puzzle className="size-4 text-muted" />
                          )}
                        </div>
                        <div className="min-w-0">
                          <div className="flex flex-wrap items-center gap-1.5">
                            <span className="truncate text-xs font-bold text-foreground">
                              {entry.name}
                            </span>
                            {entry.lang && (
                              <span className="rounded bg-white/10 px-1.5 py-0.2 text-[10px] uppercase text-muted">
                                {entry.lang}
                              </span>
                            )}
                            {entry.version && (
                              <span className="text-[10px] text-muted">v{entry.version}</span>
                            )}
                          </div>
                          <p className="mt-0.5 line-clamp-2 text-[11px] text-muted">
                            {entry.description || entry.repoName}
                          </p>
                        </div>
                      </div>

                      <button
                        type="button"
                        disabled={isInstalled || isBusy}
                        onClick={() => void handleInstallCatalogEntry(entry)}
                        className={cn(
                          'shrink-0 rounded-full px-3 py-1.5 text-[11px] font-bold transition',
                          isInstalled
                            ? 'bg-emerald-500/15 text-emerald-300'
                            : 'bg-white text-black hover:bg-white/90 disabled:opacity-60',
                        )}
                      >
                        {isBusy ? (
                          <Loader2 className="size-3 animate-spin" />
                        ) : isInstalled ? (
                          'Installed'
                        ) : (
                          'Install'
                        )}
                      </button>
                    </div>
                  )
                })}
              </div>
            )}
          </div>
        ) : (
          <div className="mt-4 space-y-2.5">
            {repos.map((repo) => (
              <div
                key={repo.id}
                className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-white/10 bg-black/25 p-3.5"
              >
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="text-xs font-bold text-foreground">{repo.name}</span>
                    <span className="rounded bg-white/10 px-1.5 py-0.5 text-[10px] font-semibold text-muted">
                      {repo.kind}
                    </span>
                    <span className="text-[11px] text-emerald-400">
                      {repo.discoveredCount} plugins
                    </span>
                  </div>
                  <p className="mt-0.5 truncate text-[11px] text-muted">{repo.url}</p>
                  {repo.lastError && (
                    <p className="mt-1 text-[11px] text-amber-300">Error: {repo.lastError}</p>
                  )}
                </div>

                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    disabled={syncingAll}
                    onClick={() => void syncRepos(repo.id).then((r) => {
                      setRepos(r.repos)
                      setCatalog(r.catalog)
                      toast(`Synced ${repo.name}`, 'success')
                    })}
                    className="rounded-full border border-white/12 bg-white/5 px-3 py-1 text-[11px] font-semibold text-foreground hover:bg-white/10"
                  >
                    Sync
                  </button>
                  {!repo.isBuiltin && (
                    <button
                      type="button"
                      disabled={busyId === repo.id}
                      onClick={() => void handleRemoveRepo(repo)}
                      className="rounded-full p-1.5 text-muted hover:bg-rose-500/15 hover:text-rose-400"
                      aria-label={`Remove ${repo.name}`}
                    >
                      <Trash2 className="size-3.5" />
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  )
}
