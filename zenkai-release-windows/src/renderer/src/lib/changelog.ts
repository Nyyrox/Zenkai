import { useEffect, useState } from 'react'
import {
  DESKTOP_REPO,
  DESKTOP_REPO_URL,
  WINDOWS_REPO,
  WINDOWS_RELEASES_URL,
  isWindowsReleaseTag,
  stripReleaseTagVersion,
} from './app'
import pkg from '../../../../package.json'

export interface ChangelogItem {
  badge: string
  title: string
  description: string
}

export interface ReleaseData {
  tag: string
  version: string
  releaseDate: string
  title: string
  tagline: string
  githubUrl: string
  webUrl: string
  downloadUrl: string | null
  downloadName: string | null
  downloadSize: number
  creditRepo: string
  creditRepoUrl: string
  highlights: ChangelogItem[]
}

/** Offline fallback; live Windows releases & changelogs load from Nyyrox/Zenkai (win-v* releases). */
export const CURRENT_RELEASE: ReleaseData = {
  tag: `v${pkg.version}-windows`,
  version: pkg.version,
  releaseDate: 'December 2026',
  title: 'Zenkai Desktop for Windows',
  tagline: 'Windows desktop build with automatic in-app update extractor, CS3 provider fixes, dedicated player view, and synced APK/Windows releases.',
  githubUrl: WINDOWS_RELEASES_URL,
  webUrl: WINDOWS_RELEASES_URL,
  downloadUrl: null,
  downloadName: `Zenkai-Desktop-${pkg.version}-Portable-x64.exe`,
  downloadSize: 0,
  creditRepo: DESKTOP_REPO,
  creditRepoUrl: DESKTOP_REPO_URL,
  highlights: [
    { badge: 'WINDOWS', title: 'Auto App Extractor & Updater', description: 'Checks newly committed Windows releases in Nyyrox/Zenkai, downloads verified builds, and extracts/launches updates in-app.' },
    { badge: 'STREAMING', title: 'CS3 Provider & HLS Playback Fixes', description: 'Repaired AllMovieLand, AnimeDubHindi, OnePace AD, AniKoto, Anikage, AniPm, and AnimeSalt with dedicated player view.' },
    { badge: 'SECURITY', title: 'SHA-256 / SHA-512 Verification', description: 'Every downloaded Windows binary is cryptographically verified before auto-extraction or launch.' },
    { badge: 'DOWNLOADS', title: 'Direct Windows .exe & Android APK', description: 'Download Windows installers directly in-app or via web alongside the official Android APK.' },
    { badge: 'CREDIT', title: 'Built on Zenkai Desktop Upstream', description: 'Core desktop shell and architecture adapted from johan-droid/Zenkai-Desktop-.' },
  ],
}

/* ---------- latest GitHub Windows release -> ReleaseData ---------- */
export interface GhAsset {
  name: string
  size: number
  browser_download_url: string
}
export interface GhRelease {
  tag_name: string
  name: string | null
  body: string | null
  html_url: string
  published_at: string | null
  draft?: boolean
  prerelease?: boolean
  assets?: GhAsset[]
}
const REPO = WINDOWS_REPO
const CACHE = 'zenkai_windows_release_cache_v4'
const TTL = 10 * 60 * 1000
const clean = (t: string) => t.replace(/\[([^\]]+)\]\([^)]*\)/g, '$1').replace(/[*_`]/g, '').trim()

const trim = (t: string, n = 130) => (t.length > n ? t.slice(0, n - 1).trimEnd() + '…' : t)
const noEmoji = (t: string) => t.replace(/^[^\p{L}\p{N}]+/u, '')

function pickWindowsAsset(assets: GhAsset[] | undefined): GhAsset | null {
  const list = assets ?? []
  return (
    list.find((a) => /\.exe$/i.test(a.name) && /setup/i.test(a.name)) ??
    list.find((a) => /\.exe$/i.test(a.name) && /portable/i.test(a.name)) ??
    list.find((a) => /\.exe$/i.test(a.name)) ??
    list.find((a) => /\.zip$/i.test(a.name) && /win|portable/i.test(a.name)) ??
    null
  )
}

function isWindowsRelease(r: GhRelease): boolean {
  if (r.draft || r.prerelease) return false
  if (isWindowsReleaseTag(r.tag_name)) return true
  const assets = r.assets ?? []
  return Boolean(pickWindowsAsset(assets)) && !assets.some((a) => /\.apk$/i.test(a.name))
}

function compareVersionsDesc(a: string, b: string): number {
  const [pa, pb] = [a, b].map((v) => v.split(/[-.]/).slice(0, 3).map((n) => parseInt(n, 10) || 0))
  return (pb[0] - pa[0]) || (pb[1] - pa[1]) || (pb[2] - pa[2])
}

/** Reads either release-body style:
 *  - changelog style: each "### Section" becomes one highlight (title = section, text = its first real bullet)
 *  - short style: first plain line = tagline, "## Heading" = badge, "- **Title** — text" = one highlight */
export function parseRelease(r: GhRelease): ReleaseData {
  const lines = (r.body ?? '').split(/\r?\n/).map((l) => l.trim())
  const sections = lines.some((l) => /^###\s/.test(l))
  let tagline = ''
  let badge = 'NEW'
  const highlights: ChangelogItem[] = []
  for (const line of lines) {
    const h = line.match(/^#{1,6}\s+(.*)/)
    const li = line.match(/^[-*+]\s+(.*)/)
    if (sections) {
      if (/^###\s/.test(line)) highlights.push({ badge: '', title: noEmoji(clean(line.replace(/^#+\s*/, ''))), description: '' })
      else if (li && highlights.length && !highlights[highlights.length - 1].description && !/:\**$/.test(li[1])) highlights[highlights.length - 1].description = trim(clean(li[1]))
    } else if (h) badge = clean(h[1]).toUpperCase()
    else if (li) {
      const b = li[1].match(/^\*\*(.+?)\*\*\s*[—–:-]*\s*(.*)$/)
      const [t, ...d] = b ? [b[1], b[2]] : clean(li[1]).split(/\s[—–-]\s|:\s/)
      highlights.push({ badge, title: clean(t), description: clean(d.join(' ')) })
    } else if (line && !tagline && !/^https?:\/\//i.test(line)) tagline = clean(line)
  }
  const winAsset = pickWindowsAsset(r.assets)
  const ver = stripReleaseTagVersion(r.tag_name)
  return {
    tag: r.tag_name,
    version: ver,
    releaseDate: r.published_at ? new Date(r.published_at).toLocaleDateString('en-US', { year: 'numeric', month: 'long', day: 'numeric' }) : '',
    title: (r.name || r.tag_name).replace(/^.*?v?\d+(\.\d+)+\s*[-–—:]\s*/i, '') || `Windows v${ver}`,
    tagline,
    githubUrl: r.html_url || WINDOWS_RELEASES_URL,
    webUrl: r.html_url || WINDOWS_RELEASES_URL,
    downloadUrl: winAsset?.browser_download_url ?? null,
    downloadName: winAsset?.name ?? null,
    downloadSize: winAsset?.size ?? 0,
    creditRepo: DESKTOP_REPO,
    creditRepoUrl: DESKTOP_REPO_URL,
    highlights: highlights.slice(0, 8),
  }
}

export interface ReleaseFeed {
  latest: ReleaseData
  history: ReleaseData[]
}

let feedPromise: Promise<ReleaseFeed> | undefined
/** Latest committed Windows releases from Nyyrox/Zenkai (cached 10 min in localStorage), falling back to upstream & static notes offline. */
export function fetchWindowsReleaseFeed(force = false): Promise<ReleaseFeed> {
  if (!force) {
    try {
      const c = JSON.parse(localStorage.getItem(CACHE) ?? 'null') as { at: number; v: ReleaseFeed } | null
      if (c && Date.now() - c.at < TTL && c.v?.latest?.version) return (feedPromise = Promise.resolve(c.v))
    } catch {}
  } else {
    feedPromise = undefined
  }

  const fetchRepo = (repo: string, allowAllAssets: boolean) =>
    fetch(`https://api.github.com/repos/${repo}/releases?per_page=50`, { headers: { Accept: 'application/vnd.github+json' } })
      .then((r) => (r.ok ? (r.json() as Promise<GhRelease[]>) : Promise.reject(r.status)))
      .then((list) => {
        const matched = (allowAllAssets ? list.filter((r) => !r.draft && !r.prerelease) : list.filter(isWindowsRelease))
          .map(parseRelease)
          .sort((a, b) => compareVersionsDesc(a.version, b.version))
        return matched
      })

  return (feedPromise ??= fetchRepo(REPO, false)
    .then(async (items) => (items.length > 0 ? items : fetchRepo(DESKTOP_REPO, true).catch(() => [])))
    .then((items) => {
      if (!items.length) throw 0
      const feed: ReleaseFeed = { latest: items[0], history: items.slice(0, 8) }
      try {
        localStorage.setItem(CACHE, JSON.stringify({ at: Date.now(), v: feed }))
      } catch {}
      return feed
    })
    .catch(() => ({ latest: CURRENT_RELEASE, history: [CURRENT_RELEASE] })))
}

export function fetchLatestRelease(): Promise<ReleaseData> {
  return fetchWindowsReleaseFeed().then((f) => f.latest)
}

export function useRelease(): { release: ReleaseData; history: ReleaseData[]; ready: boolean; appVersion: string; refresh: () => void } {
  const [s, set] = useState({ release: CURRENT_RELEASE, history: [CURRENT_RELEASE] as ReleaseData[], ready: false, appVersion: CURRENT_RELEASE.version })
  useEffect(() => {
    let off = false
    // Running app version is display-only (footer). It must never replace
    // release.version: the changelog "seen" marker is keyed on the fetched
    // release version, and mixing in the runtime version (which is the
    // Electron version in unpackaged/dev runs) makes the modal reopen.
    if (typeof window !== 'undefined' && window.zenkai?.app?.version) {
      window.zenkai.app.version().then((v) => {
        if (!off && v) set((prev) => ({ ...prev, appVersion: v }))
      }).catch(() => {})
    }
    void fetchWindowsReleaseFeed().then((feed) => !off && set((prev) => ({ ...prev, release: feed.latest, history: feed.history, ready: true })))
    return () => {
      off = true
    }
  }, [])
  const refresh = () => {
    void fetchWindowsReleaseFeed(true).then((feed) => set((prev) => ({ ...prev, release: feed.latest, history: feed.history, ready: true })))
  }
  return { ...s, refresh }
}

const STORAGE_KEY = 'zenkai_release_seen_version'
const EVENT_NAME = 'zenkai:changelog-toggle'

export function hasSeenLatestRelease(version = CURRENT_RELEASE.version): boolean {
  if (typeof window === 'undefined') return true
  try {
    return localStorage.getItem(STORAGE_KEY) === version
  } catch {
    return true
  }
}

export function markReleaseSeen(version = CURRENT_RELEASE.version): void {
  if (typeof window === 'undefined') return
  try {
    localStorage.setItem(STORAGE_KEY, version)
  } catch {}
}

export function openChangelog(): void {
  if (typeof window === 'undefined') return
  window.dispatchEvent(new CustomEvent(EVENT_NAME, { detail: { open: true } }))
}

export function closeChangelog(): void {
  if (typeof window === 'undefined') return
  window.dispatchEvent(new CustomEvent(EVENT_NAME, { detail: { open: false } }))
}

export function onChangelogToggle(callback: (open: boolean) => void): () => void {
  if (typeof window === 'undefined') return () => {}
  const handler = (e: Event) => {
    const custom = e as CustomEvent<{ open?: boolean }>
    callback(Boolean(custom.detail?.open))
  }
  window.addEventListener(EVENT_NAME, handler)
  return () => window.removeEventListener(EVENT_NAME, handler)
}

