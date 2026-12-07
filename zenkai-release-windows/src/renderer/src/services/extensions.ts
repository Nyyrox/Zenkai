import { apiUrl } from './apiBase'
import { sanitizeDownloadFilename } from '../lib/download'

export type ExtensionKind =
  | 'cs3_plugin'
  | 'stremio_addon'
  | 'js_video_provider'
  | 'js_manga_plugin'
  | 'js_novel_plugin'

export interface Cs3RuntimeStatus {
  available: boolean
  running: boolean
  javaPath: string | null
  javaVersion: string | null
  hostJarPath: string | null
  loadedCount: number
  loadedPlugins: string[]
  reason?: string
}

export interface PluginRepoSource {
  id: string
  name: string
  url: string
  kind: 'cs_plugins' | 'csx_urls' | 'stremio_addon' | 'auto'
  isBuiltin: boolean
  lastSyncedAtMs: number
  discoveredCount: number
  lastError?: string
}

export interface CuratedRepoRecommendation {
  id: string
  name: string
  description: string
  url: string
  kind: 'cs_repo' | 'stremio_addon'
  shortcode: string
  languages: string[]
  categories: string[]
  badge: string
}

export interface ExternalRepoPluginEntry {
  name: string
  internalName: string
  version: string
  description: string
  authors: string[]
  status: number
  downloadUrl: string
  iconUrl: string
  repoName: string
  repoUrl: string
  pluginKind: ExtensionKind
  lang: string
  tvTypes: string[]
  fileSizeBytes: number
  repositoryUrl: string
}

export interface InstalledExtensionPlugin {
  id: string
  serverId: string
  name: string
  kind: ExtensionKind
  version: string
  manifestUrl: string
  sourceUrl: string
  pluginFilePath: string
  entryClassName: string
  iconUrl: string
  author: string
  description: string
  types: string[]
  idPrefixes: string[]
  enabled: boolean
  repoUrl: string
  lang: string
  fileSizeBytes: number
  cs3LoadError?: string
}

export interface ExtensionSourceInfo {
  serverId: string
  name: string
  iconUrl: string
  kindLabel: string
  langCode: string
  supportedCategories: string[]
  isInstalledExternal: boolean
  isCs3: boolean
  isStremio: boolean
  isJs: boolean
  supportsMainPageBrowse: boolean
  loadError?: string
}

export interface ExtensionFilterOption {
  id: string
  name: string
  data: string
  horizontalImages?: boolean
  categoryType?: string
  apiName?: string
}

export interface ExtensionCatalogItem {
  serverId: string
  pluginName: string
  title: string
  url: string
  posterUrl: string
  year: number | null
  type: string
  subtitleTag: string
  qualityTag: string
  scoreText: string | null
  isHorizontal: boolean
  tmdbIdHint: number | null
  imdbIdHint: string | null
  apiName?: string
  dataUrlOverride?: string | null
}

export interface ExtensionLoadedEpisode {
  season: number
  episode: number
  name: string
  overview: string
  posterUrl: string
  runtime: number | null
  data: string
  dubStatus: string
}

export interface ExtensionLoadedDetail {
  serverId: string
  pluginName: string
  title: string
  url: string
  type: string
  posterUrl: string
  backdropUrl: string
  year: number | null
  plot: string
  rating: number | null
  runtimeMinutes: number | null
  tags: string[]
  dubStatuses: string[]
  episodes: ExtensionLoadedEpisode[]
  recommendations: ExtensionCatalogItem[]
  directMovieDataUrl: string | null
  tmdbIdHint: number | null
  imdbIdHint: string | null
  apiName?: string
}

export interface ExtensionStreamOption {
  quality: string
  label?: string
  audioLang?: string
  resolutionNum?: number
  format: string
  streamUrl: string
  downloadUrl: string
  headers: Record<string, string>
}

export interface ExtensionDubOption {
  id: string
  label: string
  selected?: boolean
  detailPath?: string
  apiName?: string
}

export interface ExtensionMatchCandidate {
  title: string
  url: string
  posterUrl?: string
  year?: number | null
  type?: string
  subtitleTag?: string
  qualityTag?: string
  apiName?: string
  score?: number
  selected?: boolean
}

export interface ExtensionMatchedItem {
  title: string
  url: string
  apiName?: string
  episodeLabel?: string
  dubStatus?: string
}

export interface ExtensionSubtitleOption {
  id: string
  label: string
  language: string
  url: string
  source: string
}

async function extFetch<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(apiUrl(path), init)
  if (!res.ok) {
    throw new Error(`HTTP ${res.status}`)
  }
  return (await res.json()) as T
}

export function extensionItemHref(item: ExtensionCatalogItem): string {
  // Pure TMDB item from a built-in provider can open native Movies/TV detail page directly with preferred server
  if (item.url.startsWith('tmdb://') && item.tmdbIdHint) {
    const tType = item.type === 'tv' ? 'tv' : 'movie'
    return `/movies/${tType}/${item.tmdbIdHint}?p=${encodeURIComponent(item.serverId)}`
  }
  const params = new URLSearchParams({
    source: item.serverId,
    url: item.url,
    title: item.title,
    type: item.type || 'movie',
  })
  if (item.apiName) params.set('apiName', item.apiName)
  if (item.posterUrl) params.set('poster', item.posterUrl)
  if (item.pluginName) params.set('pluginName', item.pluginName)
  return `/extension/item?${params.toString()}`
}

export function extensionWatchHref(params: {
  source: string
  url: string
  title?: string
  type?: string
  apiName?: string
  poster?: string
  pluginName?: string
  s?: number
  e?: number
  dub?: string
  data?: string
}): string {
  const p = new URLSearchParams({
    source: params.source,
    url: params.url,
  })
  if (params.title) p.set('title', params.title)
  if (params.type) p.set('type', params.type)
  if (params.apiName) p.set('apiName', params.apiName)
  if (params.poster) p.set('poster', params.poster)
  if (params.pluginName) p.set('pluginName', params.pluginName)
  if (params.s != null && params.s > 0) p.set('s', String(params.s))
  if (params.e != null && params.e > 0) p.set('e', String(params.e))
  if (params.dub) p.set('dub', params.dub)
  if (params.data) p.set('data', params.data)
  return `/extension/watch?${p.toString()}`
}

const extensionDetailCache = new Map<string, ExtensionLoadedDetail>()

export function cacheExtensionDetail(detail: ExtensionLoadedDetail): void {
  const key = `${detail.serverId}::${detail.url}`
  extensionDetailCache.set(key, detail)
  try {
    sessionStorage.setItem(`zk:ext-det:${key}`, JSON.stringify(detail))
  } catch {}
}

export function getCachedExtensionDetail(source: string, url: string): ExtensionLoadedDetail | null {
  const key = `${source}::${url}`
  const mem = extensionDetailCache.get(key)
  if (mem) return mem
  try {
    const raw = sessionStorage.getItem(`zk:ext-det:${key}`)
    if (!raw) return null
    const parsed = JSON.parse(raw) as ExtensionLoadedDetail
    extensionDetailCache.set(key, parsed)
    return parsed
  } catch {
    return null
  }
}

export function resolvePlayableExtensionUrl(raw: string | undefined | null): string {
  if (!raw) return ''
  const trimmed = raw.trim()
  if (!trimmed) return ''
  if (trimmed.startsWith('/')) return apiUrl(trimmed)
  return trimmed
}

export function buildExtensionDownloadName(
  title: string,
  episode: Pick<ExtensionLoadedEpisode, 'season' | 'episode'> | null | undefined,
  quality: string,
  format: string,
): string {
  const ext = format && /^(mkv|mp4|webm|ts|m4v)$/i.test(format) ? format.toLowerCase() : 'mp4'
  const epPart = episode
    ? ` S${String(episode.season || 1).padStart(2, '0')}E${String(episode.episode || 1).padStart(2, '0')}`
    : ''
  const qPart = quality && quality !== 'Auto' ? ` [${quality}]` : ''
  return sanitizeDownloadFilename(`${title}${epPart}${qPart}.${ext}`)
}

export async function fetchCs3Runtime(ping = false): Promise<Cs3RuntimeStatus> {
  const res = await extFetch<{ ok: boolean; runtime: Cs3RuntimeStatus }>(
    `/api/extensions/runtime${ping ? '?ping=1' : ''}`,
    { cache: 'no-store' },
  )
  return res.runtime
}

export async function fetchCuratedRepos(): Promise<CuratedRepoRecommendation[]> {
  const res = await extFetch<{ ok: boolean; items: CuratedRepoRecommendation[] }>(
    '/api/extensions/curated',
    { cache: 'no-store' },
  )
  return res.items ?? []
}

export async function fetchRepos(): Promise<PluginRepoSource[]> {
  const res = await extFetch<{ ok: boolean; repos: PluginRepoSource[] }>(
    '/api/extensions/repos',
    { cache: 'no-store' },
  )
  return res.repos ?? []
}

export async function addRepo(url: string, name?: string) {
  return extFetch<{
    ok: boolean
    repo: PluginRepoSource
    repos: PluginRepoSource[]
    catalog: ExternalRepoPluginEntry[]
    installed: InstalledExtensionPlugin[]
    error?: string
  }>('/api/extensions/repos', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ url, name }),
  })
}

export async function removeRepo(id: string) {
  return extFetch<{
    ok: boolean
    repos: PluginRepoSource[]
    catalog: ExternalRepoPluginEntry[]
  }>(`/api/extensions/repos?id=${encodeURIComponent(id)}`, {
    method: 'DELETE',
  })
}

export async function syncRepos(repoId?: string) {
  return extFetch<{
    ok: boolean
    syncedRepos: number
    entryCount: number
    repos: PluginRepoSource[]
    catalog: ExternalRepoPluginEntry[]
  }>('/api/extensions/repos/sync', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(repoId ? { repoId } : {}),
  })
}

export async function syncLiveDomains() {
  return extFetch<{ ok: boolean; count: number; domains: Record<string, string> }>(
    '/api/extensions/sync-domains',
    { method: 'POST' },
  )
}

export async function fetchRepoCatalog(): Promise<ExternalRepoPluginEntry[]> {
  const res = await extFetch<{ ok: boolean; items: ExternalRepoPluginEntry[] }>(
    '/api/extensions/catalog',
    { cache: 'no-store' },
  )
  return res.items ?? []
}

export async function fetchInstalledExtensions(): Promise<InstalledExtensionPlugin[]> {
  const res = await extFetch<{ ok: boolean; items: InstalledExtensionPlugin[] }>(
    '/api/extensions/installed',
    { cache: 'no-store' },
  )
  return res.items ?? []
}

export async function installExtension(payload: {
  url?: string
  localPath?: string
  entry?: ExternalRepoPluginEntry
}) {
  const res = await extFetch<{
    ok: boolean
    plugin?: InstalledExtensionPlugin
    installed?: InstalledExtensionPlugin[]
    error?: string
  }>('/api/extensions/install', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  })
  if (!res.ok) throw new Error(res.error || 'Extension install failed')
  return res
}

export async function toggleExtension(serverId: string, enabled: boolean) {
  return extFetch<{
    ok: boolean
    plugin?: InstalledExtensionPlugin
    installed: InstalledExtensionPlugin[]
  }>('/api/extensions/toggle', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ serverId, enabled }),
  })
}

export async function uninstallExtension(serverId: string) {
  return extFetch<{ ok: boolean; installed: InstalledExtensionPlugin[] }>(
    '/api/extensions/uninstall',
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ serverId }),
    },
  )
}

export async function fetchExtensionSources(includeBuiltins = true): Promise<ExtensionSourceInfo[]> {
  const res = await extFetch<{ ok: boolean; sources: ExtensionSourceInfo[] }>(
    `/api/extensions/sources?includeBuiltins=${includeBuiltins ? '1' : '0'}`,
    { cache: 'no-store' },
  )
  return res.sources ?? []
}

export async function fetchExtensionFilters(source: string): Promise<ExtensionFilterOption[]> {
  const res = await extFetch<{ ok: boolean; filters: ExtensionFilterOption[] }>(
    `/api/extensions/filters?source=${encodeURIComponent(source)}`,
    { cache: 'no-store' },
  )
  return res.filters ?? []
}

export async function browseExtensionCatalog(
  source: string,
  filter = '',
  name = '',
  page = 1,
  apiName = '',
  categories: string[] = [],
  signal?: AbortSignal,
): Promise<{
  items: ExtensionCatalogItem[]
  sections?: Array<{ name: string; isHorizontal: boolean; items: ExtensionCatalogItem[] }>
  hasMore: boolean
  sectionName?: string
}> {
  const p = new URLSearchParams({
    source,
    filter,
    name,
    page: String(page),
  })
  if (apiName) p.set('apiName', apiName)
  if (categories.length > 0) p.set('cat', categories.join(','))
  return extFetch(
    `/api/extensions/browse?${p.toString()}`,
    { cache: 'no-store', signal },
  )
}

export async function searchExtensionCatalog(params: {
  q: string
  source?: string
  category?: string
  categories?: string[]
  includeBuiltins?: boolean
  signal?: AbortSignal
}): Promise<{
  items?: ExtensionCatalogItem[]
  sections?: Array<{ source: ExtensionSourceInfo; items: ExtensionCatalogItem[] }>
}> {
  const p = new URLSearchParams({ q: params.q })
  if (params.source) p.set('source', params.source)
  if (params.categories?.length) p.set('cat', params.categories.join(','))
  else if (params.category) p.set('category', params.category)
  if (params.includeBuiltins === false) p.set('includeBuiltins', '0')
  return extFetch(`/api/extensions/search?${p.toString()}`, {
    cache: 'no-store',
    signal: params.signal,
  })
}

export async function resolveExtensionStream(params: {
  server: string
  title: string
  type: 'movie' | 'tv' | 'anime'
  id?: number
  ep?: number
  s?: number
  e?: number
  year?: string | null
  imdb?: string | null
  audio?: 'sub' | 'dub'
  itemUrl?: string
  apiName?: string
  dub?: string
  searchQuery?: string
}): Promise<{
  success: boolean
  server: string
  title: string
  streamUrl: string
  downloadUrl?: string
  rawStreamUrl?: string
  quality: string
  format: string
  dubs?: ExtensionDubOption[]
  matches?: ExtensionMatchCandidate[]
  matchedItem?: ExtensionMatchedItem
  streams: ExtensionStreamOption[]
  subtitles: ExtensionSubtitleOption[]
  error?: string
}> {
  const p = new URLSearchParams({
    server: params.server,
    title: params.title,
    type: params.type,
  })
  if (params.id) p.set('id', String(params.id))
  if (params.ep) p.set('ep', String(params.ep))
  if (params.s) p.set('s', String(params.s))
  if (params.e) p.set('e', String(params.e))
  if (params.year) p.set('year', params.year)
  if (params.imdb) p.set('imdb', params.imdb)
  if (params.audio) p.set('audio', params.audio)
  if (params.itemUrl) p.set('itemUrl', params.itemUrl)
  if (params.apiName) p.set('apiName', params.apiName)
  if (params.dub) p.set('dub', params.dub)
  if (params.searchQuery) p.set('searchQuery', params.searchQuery)
  return extFetch(`/api/extensions/resolve-stream?${p.toString()}`, { cache: 'no-store' })
}

export async function loadExtensionItemDetail(params: {
  source: string
  url: string
  title?: string
  type?: string
  apiName?: string
}): Promise<ExtensionLoadedDetail> {
  const res =
    params.url.length > 600
      ? await extFetch<{ ok: boolean; detail?: ExtensionLoadedDetail; error?: string }>(
          '/api/extensions/load',
          {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              source: params.source,
              url: params.url,
              title: params.title,
              type: params.type,
              apiName: params.apiName,
            }),
            cache: 'no-store',
          },
        )
      : await (() => {
          const p = new URLSearchParams({
            source: params.source,
            url: params.url,
          })
          if (params.title) p.set('title', params.title)
          if (params.type) p.set('type', params.type)
          if (params.apiName) p.set('apiName', params.apiName)
          return extFetch<{ ok: boolean; detail?: ExtensionLoadedDetail; error?: string }>(
            `/api/extensions/load?${p.toString()}`,
            { cache: 'no-store' },
          )
        })()
  if (!res.ok || !res.detail) {
    throw new Error(res.error || 'Failed to load item details from extension')
  }
  return res.detail
}

export async function loadExtensionItemLinks(params: {
  source: string
  data: string
  apiName?: string
  tmdbId?: number | null
  type?: string
  s?: number
  e?: number
  title?: string
}): Promise<{
  success: boolean
  streams: ExtensionStreamOption[]
  subtitles: ExtensionSubtitleOption[]
  error?: string
}> {
  if (params.data.length > 600) {
    return extFetch('/api/extensions/links', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        source: params.source,
        data: params.data,
        apiName: params.apiName,
        tmdbId: params.tmdbId ?? undefined,
        type: params.type,
        s: params.s,
        e: params.e,
        title: params.title,
      }),
      cache: 'no-store',
    })
  }
  const p = new URLSearchParams({
    source: params.source,
    data: params.data,
  })
  if (params.apiName) p.set('apiName', params.apiName)
  if (params.tmdbId) p.set('tmdbId', String(params.tmdbId))
  if (params.type) p.set('type', params.type)
  if (params.s) p.set('s', String(params.s))
  if (params.e) p.set('e', String(params.e))
  if (params.title) p.set('title', params.title)
  return extFetch(`/api/extensions/links?${p.toString()}`, { cache: 'no-store' })
}
