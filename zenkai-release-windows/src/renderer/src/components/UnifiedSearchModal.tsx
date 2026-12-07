import { useEffect, useMemo, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { AnimatePresence, motion } from 'framer-motion'
import {
  ArrowRight,
  Book,
  BookOpen,
  Clapperboard,
  CornerDownLeft,
  Loader2,
  Puzzle,
  Search,
  SearchX,
  Sparkles,
  Star,
  X,
} from 'lucide-react'
import { useSearch } from '../context/SearchContext'
import { cn, formatLabel, pickTitle, toScore10 } from '../lib/utils'
import { searchAnime } from '../services/anilist'
import { extensionItemHref, searchExtensionCatalog, type ExtensionCatalogItem } from '../services/extensions'
import { findOnServersHref, searchAniListManga, type AniMangaHit } from '../services/manga'
import { img, movieHref, searchAll, type MovieItem } from '../services/movies'
import { proxiedNovelImage, searchNovelsEverywhere, type NovelItem } from '../services/novel'
import type { AniMedia } from '../types/anime'

type SearchScope = 'all' | 'anime' | 'movies' | 'manga' | 'novel' | 'extensions'

interface UnifiedSearchHit {
  key: string
  category: Exclude<SearchScope, 'all'>
  title: string
  subtitle: string
  image: string
  badge: string
  score?: string | null
  href: string
}

const SCOPES: { id: SearchScope; label: string; browseTab: string }[] = [
  { id: 'all', label: 'All', browseTab: 'anime' },
  { id: 'anime', label: 'Anime', browseTab: 'anime' },
  { id: 'movies', label: 'Movies & TV', browseTab: 'movies' },
  { id: 'manga', label: 'Manga', browseTab: 'manga' },
  { id: 'novel', label: 'Novels', browseTab: 'novel' },
  { id: 'extensions', label: 'Extensions', browseTab: 'extensions' },
]

export function UnifiedSearchModal() {
  const { isOpen, seed, closeSearch } = useSearch()
  const navigate = useNavigate()
  const inputRef = useRef<HTMLInputElement>(null)
  const requestId = useRef(0)

  const [scope, setScope] = useState<SearchScope>('all')
  const [query, setQuery] = useState('')
  const [hits, setHits] = useState<UnifiedSearchHit[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [active, setActive] = useState(0)

  useEffect(() => {
    if (!isOpen) return
    setQuery(seed.query ?? '')
    setActive(0)
    const timer = window.setTimeout(() => inputRef.current?.focus(), 60)
    const prevOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      window.clearTimeout(timer)
      document.body.style.overflow = prevOverflow
    }
  }, [isOpen, seed])

  useEffect(() => {
    if (!isOpen) return
    const q = query.trim()
    const genre = seed.genre
    if (!q && !genre) {
      setHits([])
      setLoading(false)
      setError(null)
      return
    }

    setLoading(true)
    setError(null)
    const id = ++requestId.current

    const timer = window.setTimeout(() => {
      const limitPerBucket = scope === 'all' ? 5 : 15

      const run = async (): Promise<UnifiedSearchHit[]> => {
        const tasks: Array<Promise<UnifiedSearchHit[]>> = []

        if (scope === 'all' || scope === 'anime') {
          tasks.push(
            searchAnime(q, genre)
              .then((list: AniMedia[]) =>
                list.slice(0, limitPerBucket).map((m) => {
                  const s = toScore10(m.averageScore)
                  return {
                    key: `anime-${m.id}`,
                    category: 'anime' as const,
                    title: pickTitle(m.title),
                    subtitle: [formatLabel(m.format), m.seasonYear, m.episodes ? `${m.episodes} ep` : null]
                      .filter(Boolean)
                      .join(' · '),
                    image: m.coverImage.large || m.coverImage.extraLarge || '',
                    badge: 'Anime',
                    score: s ? `★ ${s}` : null,
                    href: `/anime/${m.id}`,
                  }
                }),
              )
              .catch(() => []),
          )
        }

        if ((scope === 'all' || scope === 'movies') && q) {
          tasks.push(
            searchAll(q)
              .then((list: MovieItem[]) =>
                list.slice(0, limitPerBucket).map((m) => ({
                  key: `movie-${m.type}-${m.id}`,
                  category: 'movies' as const,
                  title: m.title,
                  subtitle: [m.type === 'tv' ? 'TV Series' : 'Movie', m.year].filter(Boolean).join(' · '),
                  image: img(m.poster, 'w185') || '',
                  badge: m.type === 'tv' ? 'Series' : 'Movie',
                  score: m.rating ? `★ ${m.rating.toFixed(1)}` : null,
                  href: movieHref(m),
                })),
              )
              .catch(() => []),
          )
        }

        if ((scope === 'all' || scope === 'manga') && q) {
          tasks.push(
            searchAniListManga(q)
              .then((list: AniMangaHit[]) =>
                list.slice(0, limitPerBucket).map((m) => ({
                  key: `manga-${m.id}`,
                  category: 'manga' as const,
                  title: m.title,
                  subtitle: [m.kind || 'Manga', m.year].filter(Boolean).join(' · '),
                  image: m.cover || '',
                  badge: 'Manga',
                  score: m.score ? `★ ${m.score.toFixed(1)}` : null,
                  href: findOnServersHref(m),
                })),
              )
              .catch(() => []),
          )
        }

        if ((scope === 'all' || scope === 'novel') && q) {
          tasks.push(
            searchNovelsEverywhere(q)
              .then((list: NovelItem[]) =>
                list.slice(0, limitPerBucket).map((n) => ({
                  key: `novel-${n.source}-${n.slug}`,
                  category: 'novel' as const,
                  title: n.title,
                  subtitle: [n.source.toUpperCase(), n.stats].filter(Boolean).join(' · '),
                  image: n.source === 'lnori' && n.cover ? proxiedNovelImage(n.cover) : n.cover || '',
                  badge: 'Novel',
                  score: n.rating ? `★ ${n.rating}` : null,
                  href: `/novel/${n.source}/${encodeURIComponent(n.slug)}`,
                })),
              )
              .catch(() => []),
          )
        }

        if ((scope === 'all' || scope === 'extensions') && q) {
          tasks.push(
            searchExtensionCatalog({ q, includeBuiltins: false })
              .then((res) => {
                const flat: ExtensionCatalogItem[] = []
                if (res.sections) {
                  for (const sec of res.sections) {
                    flat.push(...sec.items)
                  }
                } else if (res.items) {
                  flat.push(...res.items)
                }
                return flat.slice(0, scope === 'extensions' ? 20 : limitPerBucket).map((item, idx) => ({
                  key: `ext-${item.serverId}-${idx}-${item.url}`,
                  category: 'extensions' as const,
                  title: item.title,
                  subtitle: [item.pluginName || item.serverId, item.year, item.qualityTag]
                    .filter(Boolean)
                    .join(' · '),
                  image: item.posterUrl || '',
                  badge: item.pluginName || item.serverId,
                  score: item.scoreText,
                  href: extensionItemHref(item),
                }))
              })
              .catch(() => []),
          )
        }

        const groups = await Promise.all(tasks)
        return groups.flat()
      }

      void run()
        .then((allHits) => {
          if (id !== requestId.current) return
          setHits(allHits)
          setActive(0)
        })
        .catch((err: unknown) => {
          if (id === requestId.current) {
            setError(err instanceof Error ? err.message : 'Search failed')
          }
        })
        .finally(() => {
          if (id === requestId.current) setLoading(false)
        })
    }, 300)

    return () => window.clearTimeout(timer)
  }, [query, seed.genre, scope, isOpen])

  const grouped = useMemo(() => {
    const order: Array<Exclude<SearchScope, 'all'>> = ['anime', 'movies', 'extensions', 'manga', 'novel']
    const labels: Record<Exclude<SearchScope, 'all'>, string> = {
      anime: 'Anime',
      movies: 'Movies & Series',
      extensions: 'Installed Extensions (.cs3 / Stremio / JS)',
      manga: 'Manga',
      novel: 'Light Novels',
    }
    return order
      .map((cat) => ({
        category: cat,
        label: labels[cat],
        items: hits.filter((h) => h.category === cat),
      }))
      .filter((g) => g.items.length > 0)
  }, [hits])

  const flatHits = useMemo(() => grouped.flatMap((g) => g.items), [grouped])

  function openHit(hit: UnifiedSearchHit) {
    closeSearch()
    navigate(hit.href)
  }

  function openInBrowse() {
    const q = query.trim()
    const targetTab =
      scope === 'all'
        ? 'extensions'
        : SCOPES.find((s) => s.id === scope)?.browseTab || 'anime'
    closeSearch()
    navigate(`/browse?tab=${encodeURIComponent(targetTab)}${q ? `&q=${encodeURIComponent(q)}` : ''}`)
  }

  function onKeyDown(e: React.KeyboardEvent) {
    if (e.key === 'Escape') closeSearch()
    else if (e.key === 'ArrowDown') {
      e.preventDefault()
      setActive((a) => Math.min(a + 1, Math.max(0, flatHits.length - 1)))
    } else if (e.key === 'ArrowUp') {
      e.preventDefault()
      setActive((a) => Math.max(a - 1, 0))
    } else if (e.key === 'Enter') {
      if (flatHits[active]) {
        openHit(flatHits[active])
      } else if (query.trim()) {
        openInBrowse()
      }
    }
  }

  const idle = !query.trim() && !seed.genre

  return (
    <AnimatePresence>
      {isOpen && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.16 }}
          onClick={closeSearch}
          className="fixed inset-0 z-50 flex items-start justify-center bg-black/75 px-4 pt-12 backdrop-blur-md sm:pt-16"
        >
          <motion.div
            initial={{ opacity: 0, y: -14, scale: 0.98 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: -10, scale: 0.98 }}
            transition={{ type: 'spring', stiffness: 460, damping: 34 }}
            onClick={(e) => e.stopPropagation()}
            onKeyDown={onKeyDown}
            role="dialog"
            aria-modal="true"
            aria-label="Unified Zenkai Search"
            className="w-full max-w-2xl overflow-hidden rounded-2xl border border-border bg-card shadow-2xl"
          >
            {/* Search Input Bar */}
            <div className="flex items-center gap-3 border-b border-border px-4 py-3.5">
              <Search className="size-4.5 shrink-0 text-muted" />
              <input
                ref={inputRef}
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Search anime, movies, series, manga, novels, or extensions..."
                className="flex-1 bg-transparent text-sm text-foreground placeholder:text-muted focus:outline-none"
              />
              {loading && <Loader2 className="size-4 animate-spin text-accent" />}
              {query && (
                <button
                  type="button"
                  onClick={() => setQuery('')}
                  className="rounded-md p-1 text-muted hover:text-foreground"
                  aria-label="Clear search"
                >
                  <X className="size-4" />
                </button>
              )}
              <button
                type="button"
                onClick={closeSearch}
                className="rounded-md border border-border px-2 py-0.5 font-mono text-[10px] text-muted hover:text-foreground"
              >
                ESC
              </button>
            </div>

            {/* Unified Scope Tabs */}
            <div className="flex flex-wrap items-center gap-1.5 border-b border-border/70 bg-background/40 px-4 py-2">
              {SCOPES.map((s) => (
                <button
                  key={s.id}
                  type="button"
                  onClick={() => setScope(s.id)}
                  className={cn(
                    'rounded-full px-3 py-1 text-xs font-medium transition',
                    scope === s.id
                      ? 'bg-white text-black font-semibold'
                      : 'text-muted hover:bg-white/5 hover:text-foreground',
                  )}
                >
                  {s.label}
                </button>
              ))}
            </div>

            {/* Results Body */}
            <div className="max-h-[60vh] overflow-y-auto p-3">
              {idle ? (
                <div className="flex flex-col items-center justify-center py-10 text-center">
                  <Sparkles className="size-8 text-accent/70" />
                  <p className="mt-3 text-sm font-semibold text-foreground">
                    One Search Across Everything
                  </p>
                  <p className="mt-1 max-w-sm text-xs text-muted">
                    Type a title to search AniList, Movies/TV, Manga, Light Novels, and installed CloudStream `.cs3` / Stremio extensions at once.
                  </p>
                  <div className="mt-4 flex flex-wrap justify-center gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        closeSearch()
                        navigate('/browse?tab=extensions')
                      }}
                      className="inline-flex items-center gap-1.5 rounded-full border border-border bg-secondary/40 px-3.5 py-1.5 text-xs font-medium text-foreground hover:bg-secondary"
                    >
                      <Puzzle className="size-3.5 text-accent" />
                      Browse Extensions
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        closeSearch()
                        navigate('/extension')
                      }}
                      className="inline-flex items-center gap-1.5 rounded-full border border-border bg-secondary/40 px-3.5 py-1.5 text-xs font-medium text-foreground hover:bg-secondary"
                    >
                      Manage .cs3 Repos
                    </button>
                  </div>
                </div>
              ) : error ? (
                <div className="py-10 text-center text-sm text-rose-400">{error}</div>
              ) : !loading && flatHits.length === 0 ? (
                <div className="flex flex-col items-center justify-center py-10 text-center">
                  <SearchX className="size-8 text-muted" />
                  <p className="mt-2 text-sm font-medium text-foreground">
                    No instant matches for “{query}”
                  </p>
                  <button
                    type="button"
                    onClick={openInBrowse}
                    className="mt-3 inline-flex items-center gap-1.5 rounded-full bg-white px-4 py-1.5 text-xs font-bold text-black hover:bg-white/90"
                  >
                    Search All Extensions &amp; Sources
                    <ArrowRight className="size-3.5" />
                  </button>
                </div>
              ) : (
                <div className="space-y-4">
                  {grouped.map((group) => (
                    <div key={group.category}>
                      <div className="mb-1.5 flex items-center justify-between px-2">
                        <span className="text-[11px] font-bold uppercase tracking-wider text-muted">
                          {group.label}
                        </span>
                        <button
                          type="button"
                          onClick={() => {
                            const targetTab =
                              group.category === 'movies' ? 'movies' : group.category
                            closeSearch()
                            navigate(
                              `/browse?tab=${targetTab}${query.trim() ? `&q=${encodeURIComponent(query.trim())}` : ''}`,
                            )
                          }}
                          className="text-[11px] font-medium text-accent hover:underline"
                        >
                          See all →
                        </button>
                      </div>

                      <div className="space-y-1">
                        {group.items.map((item) => {
                          const flatIndex = flatHits.findIndex((x) => x.key === item.key)
                          const isSelected = flatIndex === active
                          return (
                            <button
                              key={item.key}
                              type="button"
                              onMouseEnter={() => {
                                if (flatIndex >= 0) setActive(flatIndex)
                              }}
                              onClick={() => openHit(item)}
                              className={cn(
                                'flex w-full items-center gap-3 rounded-xl px-2.5 py-2 text-left transition',
                                isSelected ? 'bg-white/10' : 'hover:bg-white/5',
                              )}
                            >
                              <div className="h-12 w-9 shrink-0 overflow-hidden rounded-md bg-muted">
                                {item.image ? (
                                  <img
                                    src={item.image}
                                    alt={item.title}
                                    className="h-full w-full object-cover"
                                  />
                                ) : (
                                  <div className="flex h-full w-full items-center justify-center text-muted">
                                    {item.category === 'novel' ? (
                                      <Book className="size-4" />
                                    ) : item.category === 'manga' ? (
                                      <BookOpen className="size-4" />
                                    ) : item.category === 'extensions' ? (
                                      <Puzzle className="size-4" />
                                    ) : (
                                      <Clapperboard className="size-4" />
                                    )}
                                  </div>
                                )}
                              </div>

                              <div className="min-w-0 flex-1">
                                <div className="flex items-center gap-2">
                                  <span className="truncate text-sm font-semibold text-foreground">
                                    {item.title}
                                  </span>
                                  {item.score && (
                                    <span className="inline-flex shrink-0 items-center gap-0.5 text-[11px] font-medium text-amber-400">
                                      <Star className="size-3 fill-amber-400" />
                                      {item.score.replace('★ ', '')}
                                    </span>
                                  )}
                                </div>
                                <div className="mt-0.5 truncate text-xs text-muted">
                                  {item.subtitle || item.badge}
                                </div>
                              </div>

                              <span className="hidden shrink-0 rounded-full border border-border/80 bg-background/70 px-2 py-0.5 text-[10px] font-medium text-muted sm:inline-block">
                                {item.badge}
                              </span>
                            </button>
                          )
                        })}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>

            {/* Footer */}
            <div className="flex items-center justify-between border-t border-border/70 bg-background/50 px-4 py-2 text-[11px] text-muted">
              <div className="flex items-center gap-3">
                <span className="inline-flex items-center gap-1">
                  <CornerDownLeft className="size-3" /> Open
                </span>
                <span>↑↓ Navigate</span>
              </div>
              {query.trim() && (
                <button
                  type="button"
                  onClick={openInBrowse}
                  className="inline-flex items-center gap-1 font-semibold text-accent hover:underline"
                >
                  Open in Unified Browse
                  <ArrowRight className="size-3" />
                </button>
              )}
            </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  )
}
