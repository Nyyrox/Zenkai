import { DEFAULT_API_BASE, BASE, apiUrl } from './apiBase'
export { DEFAULT_API_BASE, BASE, apiUrl }
import { tmdbDirect, tmdbEpisodesDirect } from './tmdbDirect'
import { isCompanionActive, companionHas } from '../lib/useCompanion'
import { resolveAcdnClient, getResolveTrace, type ClientStream } from '../lib/acdnClient'
import { toast } from '../lib/toast'
import { isDesktopApp } from '../lib/shield'

/**
 * Contexts that must announce themselves to the API as a Zenkai player. The API refuses direct stream
 * extraction without it (403 "Direct stream extraction is private"). The desktop build loads
 * file:///.../index.html and routes with HashRouter, so pathname alone is not enough — the hash counts too.
 */
export const isPlayerContext = (
  loc: { pathname: string; hash: string },
  inFrame: boolean,
  desktop: boolean,
): boolean =>
  desktop ||
  inFrame ||
  loc.pathname.startsWith('/watch') ||
  loc.pathname.startsWith('/embed') ||
  loc.hash.startsWith('#/watch') ||
  loc.hash.startsWith('#/embed')

/** Cloudflare answers 429 (or its own HTML error page) once the free Workers quota is used up. */
export const failMsg = (res: Response, data: { error?: string } | null) =>
  res.status === 429 || (res.status >= 500 && !data)
    ? "We're on the free plan and today's usage limit is reached. Switch to an embed server, they work normally."
    : (data?.error ?? `Request failed (${res.status})`)

export const tmdbImg = (path: string | null | undefined, size: 'w185' | 'w300' | 'w500' | 'w780' | 'w1280' | 'original' = 'w1280') =>
  path ? `https://image.tmdb.org/t/p/${size}${path}` : null

async function getJson<T>(path: string, timeout = 20000): Promise<T> {
  const ctl = new AbortController()
  const t = window.setTimeout(() => ctl.abort(), timeout)
  try {
    const isZenkaiPlayer = isPlayerContext(
      window.location,
      window.self !== window.top,
      isDesktopApp(),
    )
    const barrier = (import.meta.env.VITE_BARRIER_TOKEN as string | undefined) || ''
    const headers: Record<string, string> = {
      ...(isZenkaiPlayer ? { 'X-Zenkai-Embed': '1' } : {}),
      ...(barrier ? { 'X-Zenkai-Barrier': barrier } : {}),
    }
    const res = await fetch(apiUrl(path), { signal: ctl.signal, headers })
    const data = await res.json().catch(() => null)
    if (!res.ok) throw new Error(failMsg(res, data as { error?: string } | null))
    return data as T
  } finally {
    window.clearTimeout(t)
  }
}

/* ---------------- AniBridge mapping + TMDB ---------------- */
export interface Mapping {
  anilist: number
  mal: number | null
  tmdb: { id: number; type: 'tv' | 'movie'; season: number | null } | null
  tvdb: number | null
  imdb: string | null
  anidb: number | null
  source: 'anibridge' | 'arm'
}

export interface WatchProvider {
  id: number
  name: string
  logo: string | null
}

export interface WatchProvidersData {
  link?: string | null
  providers: WatchProvider[]
}

export interface Tmdb {
  id: number
  type: 'tv' | 'movie'
  season: number | null
  imdbId: string | null
  logo: string | null
  backdrop: string | null
  poster?: string | null
  backdrops: string[]
  overview: string | null
  tagline: string | null
  rating: number | null
  votes: number | null
  certification: string | null
  networks: string[]
  status: string | null
  language: string | null
  seasons: number | null
  episodes: number | null
  firstAir: string | null
  lastAir: string | null
  runtime: number | null
  cast: { name: string; character: string; photo: string | null }[]
  trailer: string | null
  watchProviders?: WatchProvidersData | null
}

export interface TmdbBundle {
  mapping: Mapping | null
  tmdb: Tmdb | null
}

const tmdbMem = new Map<string, Promise<TmdbBundle>>()
const DAY = 24 * 3600e3

export function fetchTmdb(anilistId: number, title: string, format?: string | null): Promise<TmdbBundle> {
  const key = String(anilistId)
  const hit = tmdbMem.get(key)
  if (hit) return hit

  const lsKey = `zk:tmdb:v2:${key}`
  try {
    const raw = localStorage.getItem(lsKey)
    if (raw) {
      const { at, v } = JSON.parse(raw) as { at: number; v: TmdbBundle }
      if (Date.now() - at < DAY * 7 && v.tmdb) {
        const done = Promise.resolve(v)
        tmdbMem.set(key, done)
        return done
      }
    }
  } catch {
    /* ignore corrupt cache */
  }

  const q = new URLSearchParams({ id: key, title, format: format ?? '' })
  // Browser first (like Movies: no Worker request, no Worker -> proxy hop), the server route is the fallback.
  const viaServer = () => getJson<{ mapping: Mapping | null; tmdb: Tmdb | null }>(`/api/tmdb?${q}`)
  const p = tmdbDirect(anilistId, title, format)
    .then((r) => (r.tmdb ? r : viaServer()))
    .catch(viaServer)
    .then((r) => {
      const v = { mapping: r.mapping, tmdb: r.tmdb }
      if (v.tmdb) {
        try {
          localStorage.setItem(lsKey, JSON.stringify({ at: Date.now(), v }))
        } catch {
          /* storage full */
        }
      }
      return v
    })
    .catch(() => {
      tmdbMem.delete(key) // retry next time
      return { mapping: null, tmdb: null }
    })
  tmdbMem.set(key, p)
  return p
}

/** One episode, TMDB-first with AniList filling the gaps. `image` is a full url. */
export interface EpInfo {
  n: number
  name: string | null
  overview: string | null
  image: string | null
  runtime: number | null
  air: string | null
}

const epMem = new Map<string, Promise<EpInfo[]>>()
export function fetchTmdbEpisodes(tmdbId: number, season = 1): Promise<EpInfo[]> {
  const key = `${tmdbId}:${season}`
  const hit = epMem.get(key)
  if (hit) return hit
  type Raw = { n: number; name: string | null; overview: string | null; still: string | null; runtime: number | null; air: string | null }
  const p = (tmdbEpisodesDirect(tmdbId, season) as Promise<Raw[]>)
    .catch(() => getJson<{ episodes: Raw[] }>(`/api/tmdb/episodes?id=${tmdbId}&season=${season}`).then((r) => r.episodes))
    .then((rows) => rows.map((e) => ({ n: e.n, name: e.name, overview: e.overview, image: tmdbImg(e.still, 'w500'), runtime: e.runtime, air: e.air })))
    .catch(() => {
      epMem.delete(key)
      return [] as EpInfo[]
    })
  epMem.set(key, p)
  return p
}

/* ---------------- Filler lists ---------------- */
export type EpKind = 'filler' | 'mixed' | 'recap'

/** AnimeFillerList numbers the whole series; `max` lets the caller reject a list that doesn't match this entry. */
export const fetchFillerList = (titles: string[]) =>
  getJson<{ success: boolean; max?: number; filler?: number[]; mixed?: number[] }>(`/api/filler?${titles.map((t) => `t=${encodeURIComponent(t)}`).join('&')}`)

/* ---------------- Streams ---------------- */
export interface StreamResult {
  server: string
  audio: 'sub' | 'dub' | 'multi'
  /** one stream with several audio tracks (ACDN) */
  multiAudio?: boolean
  streamUrl: string
  rawStreamUrl?: string
  fallbackStreamUrl?: string
  referer?: string
  subtitles: { file: string; label: string; default?: boolean }[]
  intro: { start: number; end: number } | null
  outro: { start: number; end: number } | null
  /** resolved in this browser (extension active): the token is bound to the viewer's own IP, play it directly */
  clientResolved?: boolean
}

type StreamParams = { id: number; ep: number; server: string; audio: string; title: string; format?: string | null }

/**
 * ACDN with the Zenkai extension: resolve in the browser so the IP-bound CDN token matches the IP
 * that plays the stream (see src/lib/acdnClient.ts). Returns null when it cannot, the API route is the fallback.
 */
async function resolveInBrowser(p: StreamParams): Promise<StreamResult | null> {
  const q = {
    anilistId: p.id,
    episode: p.ep,
    title: p.title,
    isMovie: (p.format ?? '').toUpperCase() === 'MOVIE',
    lang: p.audio === 'dub' ? 'English' : p.audio === 'sub' ? 'Japanese' : '',
  }
  const c: ClientStream | null = await resolveAcdnClient(q)
  if (!c) return null
  const viaProxy = `/proxy?url=${encodeURIComponent(c.streamUrl)}&referer=${encodeURIComponent(c.referer)}`
  return {
    server: 'ACDN',
    audio: 'multi',
    multiAudio: true,
    streamUrl: c.streamUrl,
    rawStreamUrl: c.streamUrl,
    fallbackStreamUrl: apiUrl(viaProxy),
    referer: c.referer,
    subtitles: c.subtitles,
    intro: null,
    outro: null,
    clientResolved: true,
  }
}

export async function fetchStream(p: StreamParams): Promise<StreamResult> {
  const hasClientResolver = isCompanionActive() && companionHas('acdn-client')
  if (hasClientResolver && p.server === 'acdn') {
    const local = await resolveInBrowser(p).catch(() => null)
    if (local) return local
    console.info('[zenkai] browser resolver found nothing, trying the API:', getResolveTrace() || 'no details')
  }
  try {
    return await fetchStreamFromApi(p)
  } catch (e) {
    if (hasClientResolver && p.server === 'acdn') {
      const why = getResolveTrace()
      if (why) toast(`ACDN: ${why}`.slice(0, 160), 'error')
      throw new Error(`${(e as Error)?.message ?? 'Stream failed'}${why ? ` [browser: ${why}]` : ''}`)
    }
    throw e
  }
}

async function fetchStreamFromApi(p: StreamParams): Promise<StreamResult> {
  const q = new URLSearchParams({ id: String(p.id), ep: String(p.ep), server: p.server, audio: p.audio, title: p.title })
  if (p.format) q.set('format', p.format)
  const r = await getJson<StreamResult & { success: boolean; rawStreamUrl?: string; referer?: string }>(`/api/stream?${q}`, 40000)

  const proxyUrl = apiUrl(r.streamUrl)
  const hasCompanion = isCompanionActive()
  const isDesktopEngine =
    (typeof window !== 'undefined' && Boolean((window as unknown as { zenkai?: { isDesktop?: boolean } }).zenkai?.isDesktop)) ||
    proxyUrl.startsWith('http://127.0.0.1:') ||
    proxyUrl.startsWith('http://localhost:')
  let activeUrl = proxyUrl

  // FlixCloud manifests rely on enc-dec parser and require server-side key rewriting (resolving relative key.bin).
  // Server-resolved ACDN streams (ravok.buzz IP-bound manifests) must keep going through
  // the proxy: the token belongs to the server's IP. With the extension (>= 1.2.0) they never get here, because
  // fetchStream() resolves them in the browser first (src/lib/acdnClient.ts) and plays them directly.
  // In Electron Desktop, keep /proxy on loopback 127.0.0.1 so rotating CDN segment & subtitle hosts
  // (e.g. hypernest.fit, distantdaydreams.org) always receive upstream Referer headers and CORS.
  const isFlixCloud = r.server?.toLowerCase().includes('flixcloud') || r.rawStreamUrl?.includes('parse-flixcloud')
  const isAcdn = r.server?.toLowerCase().includes('acdn') || r.rawStreamUrl?.includes('ravok.buzz') || r.rawStreamUrl?.includes('as-cdn')

  // Only direct CDNs (VidStream / MegaPlay) in external web browsers bypass cloud proxy when Companion is active
  if (hasCompanion && !isDesktopEngine && !isFlixCloud && !isAcdn) {
    let directUrl = r.rawStreamUrl
    if (!directUrl && r.streamUrl && r.streamUrl.includes('url=')) {
      try {
        const u = new URL(r.streamUrl, typeof window !== 'undefined' ? window.location.href : 'http://localhost')
        directUrl = u.searchParams.get('url') || undefined
      } catch {}
    }
    if (directUrl && (directUrl.startsWith('http://') || directUrl.startsWith('https://'))) {
      activeUrl = directUrl
    }
  }

  return {
    ...r,
    streamUrl: activeUrl,
    fallbackStreamUrl: (r as any).fallbackStreamUrl ? apiUrl((r as any).fallbackStreamUrl) : proxyUrl,
    rawStreamUrl: r.rawStreamUrl,
    subtitles: (r.subtitles || []).map((s) => ({
      ...s,
      file: apiUrl(s.file),
    })),
  }
}

export async function fetchAnimeSalt(p: { id: number; ep: number; title: string; format?: string | null; server: '1' | '2' }): Promise<string> {
  const q = new URLSearchParams({ id: String(p.id), ep: String(p.ep), title: p.title, format: p.format ?? '', server: p.server, audio: 'multi' })
  const r = await getJson<{ success: boolean; embedUrl?: string; error?: string }>(`/api/embed/animesalt?${q}`, 40000)
  if (!r.embedUrl) throw new Error(r.error ?? 'Not found on AnimeSalt')
  return r.embedUrl
}

let acdnMap: Promise<Record<string, unknown>> | undefined
/** Is this AniList id in public/anime-mapping.json (the only titles ACDN can serve)? Unknown (fetch failed) counts as yes. */
export async function acdnMapped(id: number): Promise<boolean> {
  try {
    const mapUrl = typeof window !== 'undefined' && window.location.protocol === 'file:' ? './anime-mapping.json' : apiUrl('/anime-mapping.json')
    acdnMap ??= fetch(mapUrl).catch(() => fetch('./anime-mapping.json')).then((r) => r.json())
    return String(id) in (await acdnMap)
  } catch {
    acdnMap = undefined
    return true
  }
}


export interface ServerAudioInfo {
  sub: boolean
  dub: boolean
  multi?: boolean
}

export type ServerAudioMap = Record<string, ServerAudioInfo>

export async function fetchEpisodeServers(id: number, ep: number, title?: string): Promise<ServerAudioMap> {
  const q = new URLSearchParams({ id: String(id), ep: String(ep) })
  if (title) q.set('title', title)
  try {
    const res = await getJson<{ success: boolean; servers: ServerAudioMap }>(`/api/servers-available?${q}`, 15000)
    return res.servers || {}
  } catch {
    return {}
  }
}
