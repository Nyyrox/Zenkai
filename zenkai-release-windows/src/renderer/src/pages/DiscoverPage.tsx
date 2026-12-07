import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import {
  ChevronRight,
  Layers,
  Loader2,
  Puzzle,
  Search,
  SlidersHorizontal,
  X,
} from 'lucide-react'
import { AnimeCard } from '../components/AnimeCard'
import { BookCard, type BookCardItem } from '../components/BookCard'
import { BookGrid } from '../components/BookGrid'
import { CustomSelect, type Option } from '../components/CustomSelect'
import { ErrorState } from '../components/ErrorState'
import { Skeleton } from '../components/Skeleton'
import { useDebounced } from '../hooks/useDebounced'
import { GENRES } from '../lib/constants'
import { mediaToCard } from '../lib/mappers'
import { toMovieCard } from '../lib/movieCards'
import { cn, humanize } from '../lib/utils'
import { fetchCatalog } from '../services/anilist'
import {
  browseExtensionCatalog,
  extensionItemHref,
  fetchExtensionFilters,
  fetchExtensionSources,
  searchExtensionCatalog,
  type ExtensionCatalogItem,
  type ExtensionFilterOption,
  type ExtensionSourceInfo,
} from '../services/extensions'
import { fetchMangaCatalog, findOnServersHref, type AniMangaHit } from '../services/manga'
import {
  browse as browseMovies,
  MOVIE_GENRES,
  SORTS as MOVIE_SORTS,
  TV_GENRES,
  type MovieItem,
  type SortId,
} from '../services/movies'
import {
  fetchNovelHome,
  fetchNovelHomeAll,
  NOVEL_SOURCES,
  proxiedNovelImage,
  searchNovels,
  searchNovelsEverywhere,
  type NovelItem,
  type NovelSource,
} from '../services/novel'
import type { AniCardMedia } from '../types/anime'

export type DiscoverTabId = 'anime' | 'movies' | 'series' | 'manga' | 'novel' | 'extensions'
type ExtKindFilter = 'all' | 'cs3' | 'stremio' | 'builtin'

const TABS: { id: DiscoverTabId; label: string }[] = [
  { id: 'anime', label: 'Anime' },
  { id: 'movies', label: 'Movies' },
  { id: 'series', label: 'Series' },
  { id: 'manga', label: 'Manga' },
  { id: 'novel', label: 'Novels' },
  { id: 'extensions', label: 'Extensions' },
]

const ANIME_FORMATS = ['TV', 'MOVIE', 'OVA', 'ONA', 'SPECIAL', 'TV_SHORT']
const ANIME_STATUSES = ['RELEASING', 'FINISHED', 'NOT_YET_RELEASED']
const MANGA_STATUSES = ['RELEASING', 'FINISHED', 'HIATUS', 'CANCELLED']
const ANIME_SORTS: Option[] = [
  { value: '', label: 'Most popular' },
  { value: 'TRENDING_DESC', label: 'Trending now' },
  { value: 'SCORE_DESC', label: 'Highest rated' },
  { value: 'START_DATE_DESC', label: 'Newest releases' },
  { value: 'FAVOURITES_DESC', label: 'Most favourited' },
]
const YEARS = Array.from({ length: new Date().getFullYear() + 2 - 1970 }, (_, i) =>
  String(new Date().getFullYear() + 1 - i),
)

const EXT_CATEGORIES_ORDER = [
  'All',
  'Anime',
  'Movies',
  'TV Series',
  'Live TV',
  'Torrents',
  'Manga',
  'Novels',
  'Asian Dramas',
  'Cartoons',
  'Documentaries',
]

function normalizeTab(raw?: string | null): DiscoverTabId {
  switch ((raw ?? '').toLowerCase()) {
    case 'movie':
    case 'movies':
      return 'movies'
    case 'tv':
    case 'series':
      return 'series'
    case 'manga':
      return 'manga'
    case 'novel':
    case 'novels':
      return 'novel'
    case 'ext':
    case 'extension':
    case 'extensions':
      return 'extensions'
    default:
      return 'anime'
  }
}

function extItemToBookCard(item: ExtensionCatalogItem): BookCardItem {
  return {
    key: `${item.serverId}:${item.url}:${item.title}`,
    href: extensionItemHref(item),
    title: item.title,
    image: item.posterUrl,
    score: item.scoreText,
    badge: item.qualityTag || item.pluginName,
    caption:
      [item.year?.toString(), item.subtitleTag, item.pluginName]
        .filter(Boolean)
        .join(' · ') || item.pluginName,
  }
}

const mangaToCard = (m: AniMangaHit): BookCardItem => ({
  key: `anilist:${m.id}`,
  href: findOnServersHref(m),
  title: m.title,
  image: m.cover,
  score: m.score ? m.score.toFixed(1) : null,
  badge: m.kind,
  caption: [m.year, m.chapters ? `${m.chapters} ch` : m.status].filter(Boolean).join(' · '),
})

const novelToCard = (n: NovelItem): BookCardItem => ({
  key: `${n.source}:${n.slug}`,
  href: `/novel/${n.source}/${encodeURIComponent(n.slug)}`,
  title: n.title,
  image: n.source === 'lnori' && n.cover ? proxiedNovelImage(n.cover) : n.cover,
  score: n.rating,
  caption: n.stats || n.source,
  genres: n.genres,
})

function sectionHeadingForSort(sort: string, query: string): string {
  if (query.trim()) return `Results for "${query.trim()}"`
  switch (sort) {
    case 'TRENDING_DESC':
      return 'Trending Now'
    case 'SCORE_DESC':
    case 'vote_average.desc':
      return 'Highest Rated'
    case 'START_DATE_DESC':
    case 'primary_release_date.desc':
      return 'Newest Releases'
    case 'FAVOURITES_DESC':
      return 'Fan Favourites'
    default:
      return 'Most Popular'
  }
}

function matchesExtKind(src: ExtensionSourceInfo, kind: ExtKindFilter): boolean {
  switch (kind) {
    case 'cs3':
      return src.isCs3
    case 'stremio':
      return src.isStremio
    case 'builtin':
      return !src.isInstalledExternal
    default:
      return true
  }
}

function matchCategoryToMainPageFilter(
  filters: ExtensionFilterOption[],
  categories: string[],
): ExtensionFilterOption | null {
  if (!filters.length || !categories.length) return null
  return (
    filters.find((f) =>
      categories.some((cat) => {
        const low = cat.replace(/s$/i, '').toLowerCase()
        return (
          f.name.toLowerCase().includes(low) ||
          (cat === 'Movies' && f.categoryType?.toLowerCase() === 'movie') ||
          (cat === 'TV Series' && f.categoryType?.toLowerCase() === 'series') ||
          (cat === 'Live TV' && f.categoryType?.toLowerCase() === 'tv') ||
          (cat === 'Anime' && f.categoryType?.toLowerCase() === 'anime')
        )
      }),
    ) ?? null
  )
}

export default function DiscoverPage({
  defaultTab = 'anime',
  defaultSort,
}: {
  defaultTab?: DiscoverTabId
  defaultSort?: string
}) {
  const [params, setParams] = useSearchParams()
  const activeTab: DiscoverTabId = params.get('tab')
    ? normalizeTab(params.get('tab'))
    : defaultTab
  const urlQuery = params.get('q') ?? ''
  const [queryInput, setQueryInput] = useState(urlQuery)
  const debouncedQuery = useDebounced(queryInput.trim(), 360)

  const [showFilters, setShowFilters] = useState(false)

  // Standard filters (Anime / Movies / Series / Manga / Novel)
  const genre = params.get('genre') ?? ''
  const format = params.get('format') ?? ''
  const status = params.get('status') ?? ''
  const year = params.get('year') ?? ''
  const sort = params.get('sort') ?? defaultSort ?? ''
  const novelSource = (params.get('nsrc') ?? 'all') as NovelSource | 'all'

  // Extension tab filters
  const selectedExtId = params.get('ext') || params.get('source') || ''
  const rawCatsParam = params.get('cat') ?? ''
  const selectedExtCategories = useMemo(
    () =>
      rawCatsParam
        .split(',')
        .map((c) => c.trim())
        .filter((c) => Boolean(c) && c.toLowerCase() !== 'all'),
    [rawCatsParam],
  )
  const extKindFilter = (params.get('extKind') as ExtKindFilter) || 'all'
  const [extSourceFilterQuery, setExtSourceFilterQuery] = useState('')

  const patchParams = useCallback(
    (patch: Record<string, string | null>) => {
      setParams(
        (prev) => {
          const next = new URLSearchParams(prev)
          for (const [k, v] of Object.entries(patch)) {
            if (v) next.set(k, v)
            else next.delete(k)
          }
          if ('ext' in patch) next.delete('source')
          return next
        },
        { replace: true },
      )
    },
    [setParams],
  )

  useEffect(() => {
    setQueryInput(urlQuery)
  }, [urlQuery])

  useEffect(() => {
    if (debouncedQuery !== urlQuery) {
      patchParams({ q: debouncedQuery || null })
    }
  }, [debouncedQuery, urlQuery, patchParams])

  useEffect(() => {
    const label = TABS.find((t) => t.id === activeTab)?.label ?? 'Browse'
    document.title = `${label} · Search & Browse — Zenkai`
  }, [activeTab])

  const switchTab = (tab: DiscoverTabId) => {
    patchParams({
      tab,
      genre: null,
      format: null,
      status: null,
      sort: null,
      year: null,
    })
  }

  // Standard catalog state (Anime, Movies, Series, Manga, Novels)
  const [animeItems, setAnimeItems] = useState<AniCardMedia[]>([])
  const [movieItems, setMovieItems] = useState<MovieItem[]>([])
  const [mangaItems, setMangaItems] = useState<AniMangaHit[]>([])
  const [novelItems, setNovelItems] = useState<NovelItem[]>([])
  const [page, setPage] = useState(1)
  const [hasNext, setHasNext] = useState(false)
  const [loading, setLoading] = useState(false)
  const [loadingMore, setLoadingMore] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const reqSeq = useRef(0)

  const standardKey = `${activeTab}|${urlQuery}|${genre}|${format}|${status}|${year}|${sort}|${novelSource}`

  const loadStandardPage = useCallback(
    async (targetPage: number, append: boolean) => {
      const seq = ++reqSeq.current
      if (append) setLoadingMore(true)
      else {
        setLoading(true)
        setError(null)
      }

      try {
        if (activeTab === 'anime') {
          const r = await fetchCatalog(
            {
              search: urlQuery || undefined,
              genre: genre || undefined,
              format: format || undefined,
              status: status || undefined,
              year: Number(year) || undefined,
              sort: sort || 'POPULARITY_DESC',
            },
            targetPage,
          )
          if (seq !== reqSeq.current) return
          setAnimeItems((prev) => (append ? [...prev, ...r.items] : r.items))
          setHasNext(r.hasNext)
          setPage(targetPage)
        } else if (activeTab === 'movies' || activeTab === 'series') {
          const mType = activeTab === 'series' ? 'tv' : 'movie'
          const mSort = (MOVIE_SORTS.find((s) => s.id === sort)?.id ?? 'popularity.desc') as SortId
          const r = await browseMovies({
            type: mType,
            genre: Number(genre) || null,
            year,
            sort: mSort,
            query: urlQuery,
            page: targetPage,
          })
          if (seq !== reqSeq.current) return
          setMovieItems((prev) => (append ? [...prev, ...r.items] : r.items))
          setHasNext(targetPage < r.totalPages)
          setPage(targetPage)
        } else if (activeTab === 'manga') {
          const r = await fetchMangaCatalog(
            {
              search: urlQuery || undefined,
              genre: genre || undefined,
              format: format || undefined,
              status: status || undefined,
              year: Number(year) || undefined,
              sort: sort || 'POPULARITY_DESC',
            },
            targetPage,
          )
          if (seq !== reqSeq.current) return
          setMangaItems((prev) => (append ? [...prev, ...r.items] : r.items))
          setHasNext(r.hasNext)
          setPage(targetPage)
        } else if (activeTab === 'novel') {
          let list: NovelItem[] = []
          if (urlQuery) {
            list =
              novelSource === 'all'
                ? await searchNovelsEverywhere(urlQuery)
                : await searchNovels(novelSource, urlQuery)
          } else {
            const h =
              novelSource === 'all'
                ? await fetchNovelHomeAll()
                : await fetchNovelHome(novelSource)
            const seen = new Set<string>()
            list = [...h.rankings, ...h.popular, ...h.latest].filter(
              (n) => !seen.has(`${n.source}:${n.slug}`) && seen.add(`${n.source}:${n.slug}`),
            )
          }
          if (seq !== reqSeq.current) return
          setNovelItems(list)
          setHasNext(false)
          setPage(1)
        }
      } catch (err) {
        if (seq === reqSeq.current) {
          setError(err instanceof Error ? err.message : 'Request failed')
        }
      } finally {
        if (seq === reqSeq.current) {
          setLoading(false)
          setLoadingMore(false)
        }
      }
    },
    [activeTab, urlQuery, genre, format, status, year, sort, novelSource],
  )

  useEffect(() => {
    if (activeTab === 'extensions') return
    void loadStandardPage(1, false)
  }, [activeTab, standardKey, loadStandardPage])

  // Extensions Tab State (matching APK DiscoverTab.EXTENSIONS + progressive streaming)
  const [extSources, setExtSources] = useState<ExtensionSourceInfo[]>([])
  const [extSourcesLoaded, setExtSourcesLoaded] = useState(false)
  const [extFilters, setExtFilters] = useState<ExtensionFilterOption[]>([])
  const [extFiltersReadyForId, setExtFiltersReadyForId] = useState<string>('')
  const [selectedExtFilter, setSelectedExtFilter] = useState<ExtensionFilterOption | null>(null)
  const [userPickedExtFilterId, setUserPickedExtFilterId] = useState<string | null>(null)

  const [extGroupedSections, setExtGroupedSections] = useState<
    Array<{ source: ExtensionSourceInfo; items: ExtensionCatalogItem[] }>
  >([])
  const [extSingleItems, setExtSingleItems] = useState<ExtensionCatalogItem[]>([])
  const [extSingleSubSections, setExtSingleSubSections] = useState<
    Array<{ name: string; isHorizontal: boolean; items: ExtensionCatalogItem[] }>
  >([])
  const [extSingleSectionName, setExtSingleSectionName] = useState<string>('')
  const [extPage, setExtPage] = useState(1)
  const [extHasMore, setExtHasMore] = useState(false)
  const [extLoading, setExtLoading] = useState(false)
  const [extLoadingMore, setExtLoadingMore] = useState(false)
  const [extProgress, setExtProgress] = useState<{ done: number; total: number }>({
    done: 0,
    total: 0,
  })
  const [extError, setExtError] = useState<string | null>(null)
  const extSeq = useRef(0)
  const extAbortRef = useRef<AbortController | null>(null)

  useEffect(() => {
    if (activeTab !== 'extensions') return
    let cancelled = false
    fetchExtensionSources(true)
      .then((list) => {
        if (!cancelled) {
          setExtSources(list)
          setExtSourcesLoaded(true)
        }
      })
      .catch(() => {
        if (!cancelled) setExtSourcesLoaded(true)
      })
    return () => {
      cancelled = true
    }
  }, [activeTab])

  const activeSingleSource = useMemo(
    () => extSources.find((s) => s.serverId === selectedExtId) ?? null,
    [extSources, selectedExtId],
  )

  // Filtered source chips based on selected categories, kind, and quick text filter
  const visibleExtSources = useMemo(() => {
    const q = extSourceFilterQuery.trim().toLowerCase()
    return extSources.filter((src) => {
      if (src.serverId === selectedExtId) return true
      if (!matchesExtKind(src, extKindFilter)) return false
      if (selectedExtCategories.length > 0) {
        const okCat = selectedExtCategories.some((cat) =>
          src.supportedCategories.some((sc) => sc.toLowerCase() === cat.toLowerCase()),
        )
        if (!okCat) return false
      }
      if (q) {
        const hit =
          src.name.toLowerCase().includes(q) ||
          src.kindLabel.toLowerCase().includes(q) ||
          src.langCode.toLowerCase().includes(q)
        if (!hit) return false
      }
      return true
    })
  }, [extSources, selectedExtId, extKindFilter, selectedExtCategories, extSourceFilterQuery])

  // Categories available in current scope (all sources vs active single extension)
  const availableExtCategories = useMemo(() => {
    const pool = activeSingleSource ? [activeSingleSource] : extSources
    const present = new Set<string>()
    for (const s of pool) {
      for (const c of s.supportedCategories) present.add(c)
    }
    const ordered = EXT_CATEGORIES_ORDER.filter((c) => c === 'All' || present.has(c))
    const extras = Array.from(present).filter((c) => !ordered.includes(c))
    return [...ordered, ...extras]
  }, [extSources, activeSingleSource])

  // Toggle multi-select category chip (APK toggleExtCategory parity)
  const toggleExtCategory = useCallback(
    (cat: string) => {
      setUserPickedExtFilterId(null)
      if (cat === 'All') {
        patchParams({ cat: null })
        return
      }
      const exists = selectedExtCategories.some((c) => c.toLowerCase() === cat.toLowerCase())
      const next = exists
        ? selectedExtCategories.filter((c) => c.toLowerCase() !== cat.toLowerCase())
        : [...selectedExtCategories, cat]
      patchParams({ cat: next.length > 0 ? next.join(',') : null })
    },
    [selectedExtCategories, patchParams],
  )

  const selectExtensionChip = useCallback(
    (newExtId: string | null) => {
      setUserPickedExtFilterId(null)
      setExtSingleItems([])
      setExtSingleSubSections([])
      setExtSingleSectionName('')
      setExtFilters([])
      setSelectedExtFilter(null)
      setExtFiltersReadyForId('')
      if (newExtId) {
        const src = extSources.find((s) => s.serverId === newExtId)
        if (src && selectedExtCategories.length > 0) {
          const compat = selectedExtCategories.filter((cat) =>
            src.supportedCategories.some((sc) => sc.toLowerCase() === cat.toLowerCase()),
          )
          patchParams({ ext: newExtId, cat: compat.length > 0 ? compat.join(',') : null })
          return
        }
      }
      patchParams({ ext: newExtId })
    },
    [extSources, selectedExtCategories, patchParams],
  )

  // Load mainPage filters when a single extension is active
  useEffect(() => {
    if (activeTab !== 'extensions' || !selectedExtId) {
      setExtFilters([])
      setSelectedExtFilter(null)
      setExtFiltersReadyForId('')
      return
    }
    let cancelled = false
    fetchExtensionFilters(selectedExtId)
      .then((filters) => {
        if (cancelled) return
        setExtFilters(filters)
        const manual = userPickedExtFilterId
          ? filters.find((f) => f.id === userPickedExtFilterId) ?? null
          : null
        const catMatch = matchCategoryToMainPageFilter(filters, selectedExtCategories)
        setSelectedExtFilter(manual ?? catMatch ?? filters[0] ?? null)
        setExtFiltersReadyForId(selectedExtId)
      })
      .catch(() => {
        if (!cancelled) {
          setExtFilters([])
          setSelectedExtFilter(null)
          setExtFiltersReadyForId(selectedExtId)
        }
      })
    return () => {
      cancelled = true
    }
  }, [activeTab, selectedExtId, selectedExtCategories, userPickedExtFilterId])

  // Stream / Load extensions data (never hangs when 21+ sources are installed!)
  const runGroupedStreamingLoad = useCallback(
    async (
      sourcesPool: ExtensionSourceInfo[],
      query: string,
      categories: string[],
      seq: number,
      signal: AbortSignal,
    ) => {
      const targetSources = sourcesPool.filter((src) => {
        if (!matchesExtKind(src, extKindFilter)) return false
        if (categories.length === 0) return true
        return categories.some((cat) =>
          src.supportedCategories.some((sc) => sc.toLowerCase() === cat.toLowerCase()),
        )
      })

      setExtGroupedSections([])
      setExtSingleItems([])
      setExtSingleSubSections([])
      setExtHasMore(false)

      if (targetSources.length === 0) {
        setExtProgress({ done: 0, total: 0 })
        setExtLoading(false)
        return
      }

      setExtLoading(true)
      setExtError(null)
      setExtProgress({ done: 0, total: targetSources.length })

      const orderMap = new Map(targetSources.map((s, idx) => [s.serverId, idx]))
      const sectionsByServer = new Map<string, { source: ExtensionSourceInfo; items: ExtensionCatalogItem[] }>()
      let completedCount = 0
      let cursor = 0
      const CONCURRENCY = 6

      const worker = async () => {
        while (cursor < targetSources.length) {
          if (signal.aborted || seq !== extSeq.current) return
          const idx = cursor++
          const src = targetSources[idx]
          try {
            let items: ExtensionCatalogItem[] = []
            if (query) {
              const r = await searchExtensionCatalog({
                q: query,
                source: src.serverId,
                categories,
                signal,
              })
              items = r.items ?? []
            } else {
              const r = await browseExtensionCatalog(
                src.serverId,
                '',
                '',
                1,
                '',
                categories,
                signal,
              )
              items = r.items ?? []
            }
            if (signal.aborted || seq !== extSeq.current) return
            if (items.length > 0) {
              sectionsByServer.set(src.serverId, { source: src, items: items.slice(0, 20) })
              const ordered = Array.from(sectionsByServer.values()).sort(
                (a, b) => (orderMap.get(a.source.serverId) ?? 999) - (orderMap.get(b.source.serverId) ?? 999),
              )
              setExtGroupedSections(ordered)
              setExtLoading(false)
            }
          } catch {
            // Individual slow or offline extension failures never block the remaining sources
          } finally {
            completedCount += 1
            if (!signal.aborted && seq === extSeq.current) {
              setExtProgress({ done: completedCount, total: targetSources.length })
            }
          }
        }
      }

      await Promise.all(
        Array.from({ length: Math.min(CONCURRENCY, targetSources.length) }, () => worker()),
      )

      if (!signal.aborted && seq === extSeq.current) {
        setExtLoading(false)
      }
    },
    [extKindFilter],
  )

  const loadSingleExtension = useCallback(
    async (targetPage: number, append: boolean, signal?: AbortSignal) => {
      const seq = append ? extSeq.current : ++extSeq.current
      if (append) setExtLoadingMore(true)
      else {
        setExtLoading(true)
        setExtError(null)
      }

      try {
        const cleanQ = urlQuery.trim()
        if (cleanQ) {
          const r = await searchExtensionCatalog({
            q: cleanQ,
            source: selectedExtId,
            categories: selectedExtCategories,
            signal,
          })
          if (signal?.aborted || seq !== extSeq.current) return
          const items = r.items ?? []
          setExtSingleSectionName(
            `Results in ${activeSingleSource?.name ?? selectedExtId}`,
          )
          setExtSingleSubSections([])
          setExtSingleItems(items)
          setExtGroupedSections([])
          setExtHasMore(false)
          setExtPage(1)
        } else {
          const r = await browseExtensionCatalog(
            selectedExtId,
            selectedExtFilter?.data ?? '',
            selectedExtFilter?.name ?? '',
            targetPage,
            selectedExtFilter?.apiName ?? '',
            selectedExtCategories,
            signal,
          )
          if (signal?.aborted || seq !== extSeq.current) return
          const incoming = r.items ?? []
          setExtSingleSectionName(
            r.sectionName || selectedExtFilter?.name || activeSingleSource?.name || 'Catalog',
          )
          if (!append && r.sections && r.sections.length > 1) {
            setExtSingleSubSections(r.sections)
          } else if (!append) {
            setExtSingleSubSections([])
          }
          setExtSingleItems((prev) => {
            if (!append) return incoming
            const seen = new Set(prev.map((x) => `${x.serverId}:${x.url}`))
            const fresh = incoming.filter((x) => !seen.has(`${x.serverId}:${x.url}`))
            return [...prev, ...fresh]
          })
          setExtGroupedSections([])
          setExtHasMore(Boolean(r.hasMore) && incoming.length > 0)
          setExtPage(targetPage)
        }
      } catch (err) {
        if (!signal?.aborted && seq === extSeq.current) {
          setExtError(err instanceof Error ? err.message : 'Extension query failed')
        }
      } finally {
        if (!signal?.aborted && seq === extSeq.current) {
          setExtLoading(false)
          setExtLoadingMore(false)
        }
      }
    },
    [selectedExtId, urlQuery, selectedExtCategories, selectedExtFilter, activeSingleSource?.name],
  )

  useEffect(() => {
    if (activeTab !== 'extensions' || !extSourcesLoaded) return

    extAbortRef.current?.abort()
    const ctl = new AbortController()
    extAbortRef.current = ctl

    if (!selectedExtId) {
      const seq = ++extSeq.current
      void runGroupedStreamingLoad(
        extSources,
        urlQuery.trim(),
        selectedExtCategories,
        seq,
        ctl.signal,
      )
    } else {
      if (extFiltersReadyForId !== selectedExtId) return
      void loadSingleExtension(1, false, ctl.signal)
    }

    return () => {
      ctl.abort()
    }
  }, [
    activeTab,
    extSourcesLoaded,
    extSources,
    selectedExtId,
    urlQuery,
    selectedExtCategories,
    extKindFilter,
    extFiltersReadyForId,
    selectedExtFilter,
    runGroupedStreamingLoad,
    loadSingleExtension,
  ])

  const selectExtMainPageFilter = (filt: ExtensionFilterOption) => {
    setUserPickedExtFilterId(filt.id)
    setSelectedExtFilter(filt)
    if (queryInput.trim() || urlQuery.trim()) {
      setQueryInput('')
      patchParams({ q: null })
    }
  }

  // Auto infinite scroll sentinel (matching APK LazyVerticalGrid near-end trigger)
  const sentinelRef = useRef<HTMLDivElement>(null)
  useEffect(() => {
    const node = sentinelRef.current
    if (!node) return
    const observer = new IntersectionObserver(
      (entries) => {
        const hit = entries[0]?.isIntersecting
        if (!hit) return
        if (activeTab === 'extensions') {
          if (selectedExtId && !urlQuery.trim() && extHasMore && !extLoading && !extLoadingMore) {
            void loadSingleExtension(extPage + 1, true)
          }
        } else if (hasNext && !loading && !loadingMore) {
          void loadStandardPage(page + 1, true)
        }
      },
      { rootMargin: '400px' },
    )
    observer.observe(node)
    return () => observer.disconnect()
  }, [
    activeTab,
    selectedExtId,
    urlQuery,
    extHasMore,
    extLoading,
    extLoadingMore,
    extPage,
    hasNext,
    loading,
    loadingMore,
    page,
    loadSingleExtension,
    loadStandardPage,
  ])

  // Genre & sort definitions for standard tabs
  const genreOptions: Option[] = useMemo(() => {
    if (activeTab === 'movies') {
      return [{ value: '', label: 'All genres' }, ...MOVIE_GENRES.map((g) => ({ value: String(g.id), label: g.name }))]
    }
    if (activeTab === 'series') {
      return [{ value: '', label: 'All genres' }, ...TV_GENRES.map((g) => ({ value: String(g.id), label: g.name }))]
    }
    if (activeTab === 'anime' || activeTab === 'manga') {
      return [{ value: '', label: 'All genres' }, ...GENRES.map((g) => ({ value: g.name, label: g.name }))]
    }
    return []
  }, [activeTab])

  const activeMovieSorts = useMemo<Option[]>(
    () => MOVIE_SORTS.map((s) => ({ value: s.id === 'popularity.desc' ? '' : s.id, label: s.label })),
    [],
  )

  const activeStdFilterCount = [genre, format, status, year].filter(Boolean).length

  const searchPlaceholder =
    activeTab === 'extensions'
      ? selectedExtId
        ? `Search in ${activeSingleSource?.name ?? 'extension'}…`
        : 'Search across all installed .cs3, Stremio & built-in extensions…'
      : activeTab === 'movies'
        ? 'Search movies…'
        : activeTab === 'series'
          ? 'Search TV series…'
          : activeTab === 'manga'
            ? 'Search manga, manhwa, manhua…'
            : activeTab === 'novel'
              ? 'Search light & web novels…'
              : 'Search anime by title, studio or tag…'

  return (
    <main className="mx-auto max-w-7xl px-4 pb-28 pt-8 sm:px-6 sm:pt-10">
      {/* Header + Unified Search Bar */}
      <div className="mb-6 flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
        <div>
          <p className="eyebrow text-accent">Discover &amp; Search</p>
          <h1 className="mt-1 font-display text-3xl font-extrabold tracking-tight sm:text-4xl">
            {TABS.find((t) => t.id === activeTab)?.label ?? 'Browse'}
          </h1>
        </div>

        <div className="flex w-full items-center gap-2 md:max-w-xl">
          <label className="relative flex-1">
            <span className="sr-only">{searchPlaceholder}</span>
            <Search className="pointer-events-none absolute left-4 top-1/2 size-4 -translate-y-1/2 text-muted" />
            <input
              id="discover-search"
              type="search"
              value={queryInput}
              onChange={(e) => setQueryInput(e.target.value)}
              placeholder={searchPlaceholder}
              className="h-11 w-full rounded-full border border-border bg-card/80 pl-11 pr-10 text-sm outline-none transition placeholder:text-muted focus:border-accent focus:ring-2 focus:ring-accent/25 [&::-webkit-search-cancel-button]:hidden"
            />
            {queryInput && (
              <button
                type="button"
                aria-label="Clear search"
                onClick={() => {
                  setQueryInput('')
                  patchParams({ q: null })
                }}
                className="absolute right-3 top-1/2 grid size-7 -translate-y-1/2 place-items-center rounded-full text-muted transition hover:bg-foreground/10 hover:text-foreground"
              >
                <X className="size-4" />
              </button>
            )}
          </label>

          {activeTab !== 'extensions' && activeTab !== 'novel' && (
            <button
              type="button"
              onClick={() => setShowFilters((v) => !v)}
              title="Toggle advanced filters"
              className={cn(
                'relative inline-flex h-11 shrink-0 items-center gap-2 rounded-full border px-4 text-xs font-semibold transition',
                showFilters || activeStdFilterCount > 0
                  ? 'border-accent/40 bg-accent/10 text-foreground'
                  : 'border-border bg-card/70 text-muted hover:text-foreground',
              )}
            >
              <SlidersHorizontal className="size-4" />
              <span className="hidden sm:inline">Filters</span>
              {activeStdFilterCount > 0 && (
                <span className="grid size-4 place-items-center rounded-full bg-accent text-[10px] font-bold text-accent-fg">
                  {activeStdFilterCount}
                </span>
              )}
            </button>
          )}
        </div>
      </div>

      {/* Top Category Tabs (APK DiscoverScreen.kt parity) */}
      <div className="no-scrollbar mb-6 flex items-center gap-2 overflow-x-auto pb-1">
        {TABS.map((t) => {
          const active = activeTab === t.id
          return (
            <button
              key={t.id}
              type="button"
              onClick={() => switchTab(t.id)}
              className={cn(
                'inline-flex shrink-0 items-center gap-1.5 rounded-full px-4 py-2 text-xs font-semibold transition active:scale-95',
                active
                  ? 'bg-accent text-accent-fg shadow-md shadow-accent/20'
                  : 'border border-border bg-card/60 text-muted hover:text-foreground',
              )}
            >
              {t.id === 'extensions' && <Puzzle className="size-3.5" />}
              {t.label}
            </button>
          )
        })}
        <Link
          to="/extension"
          className="ml-auto inline-flex shrink-0 items-center gap-1.5 rounded-full border border-border/80 bg-card/60 px-3.5 py-2 text-xs font-semibold text-muted transition hover:border-accent/40 hover:text-foreground"
        >
          <Layers className="size-3.5 text-accent" />
          Manage Extensions &amp; .CS3
        </Link>
      </div>

      {/* Extensions Tab Content */}
      {activeTab === 'extensions' ? (
        <div className="space-y-6">
          {/* Source & Category Filter Console */}
          <div className="space-y-3 rounded-2xl border border-border/70 bg-card/45 p-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-2">
                <span className="text-[11px] font-bold uppercase tracking-wider text-muted">
                  Extensions ({visibleExtSources.length}/{extSources.length})
                </span>
                {extProgress.total > 0 && extProgress.done < extProgress.total && !selectedExtId && (
                  <span className="inline-flex items-center gap-1.5 rounded-full border border-accent/30 bg-accent/10 px-2.5 py-0.5 text-[11px] font-semibold text-accent">
                    <Loader2 className="size-3 animate-spin" />
                    Scanning {extProgress.done}/{extProgress.total}…
                  </span>
                )}
              </div>

              <div className="flex flex-wrap items-center gap-2">
                {extSources.length > 6 && (
                  <input
                    value={extSourceFilterQuery}
                    onChange={(e) => setExtSourceFilterQuery(e.target.value)}
                    placeholder="Filter extension list…"
                    className="h-7 w-44 rounded-full border border-border bg-background/60 px-3 text-[11px] text-foreground placeholder:text-muted focus:border-accent focus:outline-none"
                  />
                )}
                {(['all', 'cs3', 'stremio', 'builtin'] as const).map((kind) => (
                  <button
                    key={kind}
                    type="button"
                    onClick={() => patchParams({ extKind: kind === 'all' ? null : kind })}
                    className={cn(
                      'rounded-full px-2.5 py-0.5 text-[11px] font-semibold transition',
                      extKindFilter === kind
                        ? 'bg-foreground text-background'
                        : 'border border-border/70 bg-card text-muted hover:text-foreground',
                    )}
                  >
                    {kind === 'all'
                      ? 'All Types'
                      : kind === 'cs3'
                        ? '.CS3'
                        : kind === 'stremio'
                          ? 'Stremio'
                          : 'Built-in'}
                  </button>
                ))}
                {selectedExtId && (
                  <button
                    type="button"
                    onClick={() => selectExtensionChip(null)}
                    className="ml-1 text-xs font-semibold text-accent hover:underline"
                  >
                    All extensions →
                  </button>
                )}
              </div>
            </div>

            {/* Extension Selector Chips */}
            <div className="no-scrollbar flex items-center gap-2 overflow-x-auto pb-1">
              <button
                type="button"
                onClick={() => selectExtensionChip(null)}
                className={cn(
                  'shrink-0 rounded-full px-3.5 py-1.5 text-xs font-semibold transition',
                  !selectedExtId
                    ? 'bg-foreground text-background'
                    : 'border border-border bg-card text-muted hover:text-foreground',
                )}
              >
                All Extensions
              </button>
              {visibleExtSources.map((src) => {
                const selected = selectedExtId === src.serverId
                return (
                  <button
                    key={src.serverId}
                    type="button"
                    onClick={() => selectExtensionChip(selected ? null : src.serverId)}
                    className={cn(
                      'inline-flex shrink-0 items-center gap-2 rounded-full px-3.5 py-1.5 text-xs font-semibold transition',
                      selected
                        ? 'bg-foreground text-background'
                        : 'border border-border bg-card text-muted hover:text-foreground',
                    )}
                  >
                    {src.iconUrl && (
                      <img
                        src={src.iconUrl}
                        alt=""
                        className="size-4 rounded-full object-cover"
                        onError={(e) => {
                          e.currentTarget.style.display = 'none'
                        }}
                      />
                    )}
                    <span>{src.name}</span>
                    <span
                      className={cn(
                        'rounded px-1.5 py-0.5 text-[10px] font-bold',
                        selected
                          ? 'bg-background/15 text-background'
                          : 'bg-accent/15 text-accent',
                      )}
                    >
                      {src.kindLabel}
                    </span>
                  </button>
                )
              })}
            </div>

            {/* Multi-Select Category Filter Chips (APK DiscoverScreen parity — stays visible in All AND multi-category single ext!) */}
            {availableExtCategories.length > 1 && (
              <div className="no-scrollbar flex items-center gap-1.5 overflow-x-auto pt-1">
                {availableExtCategories.map((c) => {
                  const active =
                    c === 'All'
                      ? selectedExtCategories.length === 0
                      : selectedExtCategories.some((x) => x.toLowerCase() === c.toLowerCase())
                  return (
                    <button
                      key={c}
                      type="button"
                      onClick={() => toggleExtCategory(c)}
                      className={cn(
                        'shrink-0 rounded-full border px-3 py-1 text-[11px] font-medium transition',
                        active
                          ? 'border-accent/60 bg-accent/15 text-foreground font-semibold'
                          : 'border-border/60 bg-transparent text-muted hover:text-foreground',
                      )}
                    >
                      {c}
                    </button>
                  )
                })}
              </div>
            )}

            {/* Single-Extension Dynamic mainPage Filter Tabs (kept accessible even while searching!) */}
            {selectedExtId && extFilters.length > 0 && (
              <div className="no-scrollbar flex items-center gap-1.5 overflow-x-auto pt-1">
                {extFilters.map((f) => {
                  const active = !urlQuery.trim() && selectedExtFilter?.id === f.id
                  return (
                    <button
                      key={f.id}
                      type="button"
                      onClick={() => selectExtMainPageFilter(f)}
                      className={cn(
                        'shrink-0 rounded-full border px-3 py-1 text-[11px] font-semibold transition',
                        active
                          ? 'border-foreground bg-foreground text-background'
                          : 'border-border bg-card/60 text-muted hover:text-foreground',
                      )}
                    >
                      {f.name}
                    </button>
                  )
                })}
              </div>
            )}
          </div>

          {extError ? (
            <ErrorState
              message={extError}
              onRetry={() => {
                if (selectedExtId) void loadSingleExtension(1, false)
              }}
            />
          ) : !selectedExtId ? (
            extLoading && extGroupedSections.length === 0 ? (
              <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
                {Array.from({ length: 12 }).map((_, i) => (
                  <Skeleton key={i} className="aspect-[2/3] w-full rounded-2xl" />
                ))}
              </div>
            ) : extGroupedSections.length === 0 ? (
              <div className="rounded-3xl border border-border bg-card/50 p-10 text-center">
                <Puzzle className="mx-auto size-10 text-accent" />
                <h2 className="mt-3 font-display text-xl font-bold">
                  {urlQuery.trim()
                    ? `No extension matches for "${urlQuery.trim()}"`
                    : 'No extension items loaded'}
                </h2>
                <p className="mx-auto mt-2 max-w-md text-xs text-muted">
                  Try picking a specific extension chip above, adjusting category filters, or managing installed `.cs3` / Stremio extensions.
                </p>
                <div className="mt-5 flex flex-wrap justify-center gap-2">
                  {(selectedExtCategories.length > 0 || extKindFilter !== 'all') && (
                    <button
                      type="button"
                      onClick={() => patchParams({ cat: null, extKind: null })}
                      className="rounded-full border border-border bg-card px-5 py-2.5 text-xs font-semibold text-foreground hover:bg-card-2"
                    >
                      Reset Extension Filters
                    </button>
                  )}
                  <Link
                    to="/extension"
                    className="inline-flex items-center gap-2 rounded-full bg-accent px-5 py-2.5 text-xs font-bold text-accent-fg transition hover:brightness-110"
                  >
                    Open Extension &amp; .CS3 Manager
                  </Link>
                </div>
              </div>
            ) : (
              <div className="space-y-10">
                {extGroupedSections.map((sec) => (
                  <section key={sec.source.serverId} className="space-y-3">
                    <div className="flex items-center justify-between gap-2">
                      <div className="flex items-center gap-2.5">
                        <h2 className="font-display text-xl font-bold tracking-tight">
                          {sec.source.name}
                        </h2>
                        <span className="rounded-full bg-accent/15 px-2.5 py-0.5 text-[11px] font-bold text-accent">
                          {sec.source.kindLabel}
                        </span>
                        <span className="text-xs text-muted">{sec.items.length}</span>
                      </div>
                      <button
                        type="button"
                        onClick={() => selectExtensionChip(sec.source.serverId)}
                        className="inline-flex items-center gap-1 text-xs font-semibold text-muted transition hover:text-foreground"
                      >
                        Browse all <ChevronRight className="size-3.5" />
                      </button>
                    </div>

                    <div className="no-scrollbar flex gap-4 overflow-x-auto pb-2 snap-x">
                      {sec.items.map((item, idx) => (
                        <BookCard
                          key={`${item.serverId}:${item.url}:${idx}`}
                          item={extItemToBookCard(item)}
                          index={idx}
                        />
                      ))}
                    </div>
                  </section>
                ))}
              </div>
            )
          ) : (
            <div className="space-y-5">
              {/* Single Extension Header (APK lines 1232-1258 parity) */}
              <div className="flex items-center justify-between gap-3">
                <h2 className="font-display text-xl font-bold tracking-tight">
                  {extSingleSectionName || activeSingleSource?.name || 'Extension'}
                </h2>
                <button
                  type="button"
                  onClick={() => selectExtensionChip(null)}
                  className="text-xs font-semibold text-accent hover:underline"
                >
                  All extensions →
                </button>
              </div>

              {extSingleSubSections.length > 1 && !urlQuery.trim() && !extLoading ? (
                <div className="space-y-8">
                  {extSingleSubSections.map((sec, sIdx) => (
                    <section key={`${sec.name}-${sIdx}`} className="space-y-3">
                      <h3 className="font-display text-lg font-bold text-foreground">{sec.name}</h3>
                      <div className="no-scrollbar flex gap-4 overflow-x-auto pb-2 snap-x">
                        {sec.items.map((item, i) => (
                          <BookCard
                            key={`${item.serverId}:${item.url}:${i}`}
                            item={extItemToBookCard(item)}
                            index={i}
                          />
                        ))}
                      </div>
                    </section>
                  ))}
                </div>
              ) : (
                <BookGrid
                  items={extSingleItems.map(extItemToBookCard)}
                  loading={extLoading}
                  empty={
                    urlQuery.trim()
                      ? `Nothing found for "${urlQuery.trim()}" on ${activeSingleSource?.name ?? 'this extension'}.`
                      : activeSingleSource && !activeSingleSource.supportsMainPageBrowse
                        ? `${activeSingleSource.name} supports direct search — type a title above.`
                        : 'Try another filter chip or search query.'
                  }
                />
              )}

              {extHasMore && !urlQuery.trim() && (
                <div className="flex justify-center pt-4">
                  <button
                    type="button"
                    disabled={extLoadingMore}
                    onClick={() => void loadSingleExtension(extPage + 1, true)}
                    className="inline-flex items-center gap-2 rounded-full border border-border bg-card px-6 py-2.5 text-xs font-semibold transition hover:bg-foreground hover:text-background disabled:opacity-50"
                  >
                    {extLoadingMore && <Loader2 className="size-3.5 animate-spin" />}
                    Load more
                  </button>
                </div>
              )}
              <div ref={sentinelRef} className="h-4" />
            </div>
          )}
        </div>
      ) : (
        /* Standard Unified Browse Tabs — APK DiscoverScreen Explore + Filter Chips + Sort Header + Infinite Scroll */
        <div className="space-y-5">
          {/* Quick Explore / Genre Chips or Novel Source Chips */}
          {activeTab === 'novel' ? (
            <div className="space-y-2">
              <p className="text-xs font-bold uppercase tracking-wider text-muted">Sources</p>
              <div className="no-scrollbar flex items-center gap-2 overflow-x-auto pb-1">
                <button
                  type="button"
                  onClick={() => patchParams({ nsrc: null })}
                  className={cn(
                    'shrink-0 rounded-full px-4 py-1.5 text-xs font-semibold transition',
                    novelSource === 'all'
                      ? 'bg-foreground text-background'
                      : 'border border-border bg-card text-muted hover:text-foreground',
                  )}
                >
                  All Sources
                </button>
                {NOVEL_SOURCES.map((s) => (
                  <button
                    key={s.id}
                    type="button"
                    onClick={() => patchParams({ nsrc: s.id })}
                    className={cn(
                      'shrink-0 rounded-full px-4 py-1.5 text-xs font-semibold transition',
                      novelSource === s.id
                        ? 'bg-foreground text-background'
                        : 'border border-border bg-card text-muted hover:text-foreground',
                    )}
                  >
                    {s.label}
                  </button>
                ))}
              </div>
            </div>
          ) : (
            genreOptions.length > 1 && (
              <div className="space-y-2">
                <div className="flex items-center justify-between">
                  <p className="text-xs font-bold uppercase tracking-wider text-muted">Explore</p>
                  {activeStdFilterCount > 0 && (
                    <button
                      type="button"
                      onClick={() =>
                        patchParams({ genre: null, format: null, status: null, year: null })
                      }
                      className="text-xs font-semibold text-accent hover:underline"
                    >
                      Clear filters ({activeStdFilterCount})
                    </button>
                  )}
                </div>
                <div className="no-scrollbar flex items-center gap-2 overflow-x-auto pb-1">
                  {genreOptions
                    .filter((opt) => opt.value !== '')
                    .map((g) => {
                      const active = genre === g.value
                      return (
                        <button
                          key={g.value}
                          type="button"
                          onClick={() => patchParams({ genre: active ? null : g.value })}
                          className={cn(
                            'shrink-0 rounded-full border px-3.5 py-1.5 text-xs font-medium transition active:scale-95',
                            active
                              ? 'border-foreground bg-foreground text-background font-semibold'
                              : 'border-border/80 bg-card/60 text-muted hover:text-foreground',
                          )}
                        >
                          {g.label}
                        </button>
                      )
                    })}
                </div>
              </div>
            )
          )}

          {/* Collapsible Advanced Filters Sheet */}
          {showFilters && activeTab !== 'novel' && (
            <div className="grid grid-cols-2 gap-3 rounded-2xl border border-border/60 bg-card/45 p-4 sm:grid-cols-4">
              {genreOptions.length > 0 && (
                <CustomSelect
                  label="Genre"
                  placeholder="All genres"
                  value={genre}
                  onChange={(v) => patchParams({ genre: v || null })}
                  options={genreOptions}
                />
              )}

              {activeTab === 'anime' && (
                <CustomSelect
                  label="Format"
                  placeholder="Any format"
                  value={format}
                  onChange={(v) => patchParams({ format: v || null })}
                  options={[
                    { value: '', label: 'Any format' },
                    ...ANIME_FORMATS.map((f) => ({
                      value: f,
                      label: f === 'TV_SHORT' ? 'TV Short' : humanize(f),
                    })),
                  ]}
                />
              )}

              {activeTab === 'manga' && (
                <CustomSelect
                  label="Format"
                  placeholder="Any format"
                  value={format}
                  onChange={(v) => patchParams({ format: v || null })}
                  options={[
                    { value: '', label: 'Any format' },
                    { value: 'MANGA', label: 'Series' },
                    { value: 'ONE_SHOT', label: 'One-shot' },
                  ]}
                />
              )}

              {(activeTab === 'anime' || activeTab === 'manga') && (
                <CustomSelect
                  label="Status"
                  placeholder="Any status"
                  value={status}
                  onChange={(v) => patchParams({ status: v || null })}
                  options={[
                    { value: '', label: 'Any status' },
                    ...(activeTab === 'anime' ? ANIME_STATUSES : MANGA_STATUSES).map((s) => ({
                      value: s,
                      label: humanize(s),
                    })),
                  ]}
                />
              )}

              <CustomSelect
                label="Year"
                placeholder="Any year"
                value={year}
                onChange={(v) => patchParams({ year: v || null })}
                options={[{ value: '', label: 'Any year' }, ...YEARS.map((y) => ({ value: y, label: y }))]}
              />
            </div>
          )}

          {/* APK-Style Section Header + Inline Sort Selector */}
          <div className="flex items-center justify-between gap-4 pt-1">
            <h2 className="font-display text-lg font-bold tracking-tight sm:text-xl">
              {sectionHeadingForSort(sort, urlQuery)}
            </h2>
            {!urlQuery.trim() && activeTab !== 'novel' && (
              <div className="w-52 shrink-0">
                <CustomSelect
                  label="Sort"
                  prefix="Sort:"
                  placeholder="Most popular"
                  value={sort}
                  onChange={(v) => patchParams({ sort: v || null })}
                  options={
                    activeTab === 'movies' || activeTab === 'series'
                      ? activeMovieSorts
                      : ANIME_SORTS
                  }
                />
              </div>
            )}
          </div>

          {error ? (
            <ErrorState message={error} onRetry={() => void loadStandardPage(1, false)} />
          ) : activeTab === 'anime' ? (
            loading ? (
              <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
                {Array.from({ length: 18 }).map((_, i) => (
                  <Skeleton key={i} className="aspect-[2/3] w-full rounded-2xl" />
                ))}
              </div>
            ) : animeItems.length === 0 ? (
              <p className="py-12 text-center text-sm text-muted">No anime matched those filters.</p>
            ) : (
              <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6">
                {animeItems.map((m, i) => (
                  <AnimeCard key={m.id} item={mediaToCard(m)} index={i} fluid />
                ))}
              </div>
            )
          ) : (
            <BookGrid
              items={
                activeTab === 'movies' || activeTab === 'series'
                  ? movieItems.map(toMovieCard)
                  : activeTab === 'manga'
                    ? mangaItems.map(mangaToCard)
                    : novelItems.map(novelToCard)
              }
              loading={loading}
              empty="Nothing matched those filters."
            />
          )}

          {hasNext && !loading && (
            <div className="flex justify-center pt-4">
              <button
                type="button"
                disabled={loadingMore}
                onClick={() => void loadStandardPage(page + 1, true)}
                className="inline-flex items-center gap-2 rounded-full border border-border bg-card px-6 py-2.5 text-xs font-semibold transition hover:bg-foreground hover:text-background disabled:opacity-50"
              >
                {loadingMore && <Loader2 className="size-3.5 animate-spin" />}
                Load more
              </button>
            </div>
          )}
          <div ref={sentinelRef} className="h-4" />
        </div>
      )}
    </main>
  )
}
