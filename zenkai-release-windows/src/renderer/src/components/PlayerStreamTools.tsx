import { useEffect, useState } from 'react'
import { Check, ChevronDown, ChevronUp, Headphones, Layers, Loader2, Play, Search, Sparkles, X } from 'lucide-react'
import { cn } from '../lib/utils'
import {
  loadExtensionItemDetail,
  searchExtensionCatalog,
  type ExtensionCatalogItem,
  type ExtensionDubOption,
  type ExtensionLoadedDetail,
  type ExtensionLoadedEpisode,
  type ExtensionMatchCandidate,
} from '../services/extensions'

export interface PlayerStreamOption {
  label: string
  format?: string
  audioLang?: string
  url: string
}

export interface PlayerDirectPick {
  serverId: string
  itemUrl: string
  apiName?: string
  title: string
  episode?: number
  season?: number
  epData?: string
  dubStatus?: string
}

interface PlayerStreamToolsProps {
  title: string
  currentEpisode?: number
  currentSeason?: number
  activeServerId: string
  activeServerName: string
  isExtensionServer: boolean
  matchedItem?: {
    title: string
    url: string
    apiName?: string
    episodeLabel?: string
    dubStatus?: string
  } | null
  matches?: ExtensionMatchCandidate[]
  onSelectMatch?: (cand: ExtensionMatchCandidate) => void
  dubs?: ExtensionDubOption[]
  activeDubId?: string | null
  onSelectDub?: (dubId: string) => void
  streams?: PlayerStreamOption[]
  activeStreamIdx?: number
  onSelectStreamIdx?: (idx: number) => void
  onSelectDirectPick: (pick: PlayerDirectPick) => void
  /** Optional external open state control (e.g. opened from error state button) */
  searchOpen?: boolean
  onSearchOpenChange?: (open: boolean) => void
  /** Optional categories filter when searching across all servers (e.g. ['Movies', 'TV Series']) */
  categories?: string[]
  disabled?: boolean
}

export function PlayerStreamTools({
  title,
  currentEpisode = 1,
  currentSeason = 1,
  activeServerId,
  activeServerName,
  isExtensionServer,
  matchedItem,
  matches = [],
  onSelectMatch,
  dubs = [],
  activeDubId,
  onSelectDub,
  streams = [],
  activeStreamIdx = 0,
  onSelectStreamIdx,
  onSelectDirectPick,
  searchOpen: controlledOpen,
  onSearchOpenChange,
  categories,
  disabled = false,
}: PlayerStreamToolsProps) {
  const [internalOpen, setInternalOpen] = useState(false)
  const searchOpen = controlledOpen ?? internalOpen
  const setSearchOpen = (next: boolean) => {
    setInternalOpen(next)
    onSearchOpenChange?.(next)
  }

  const [query, setQuery] = useState(title)
  const [scope, setScope] = useState<'current' | 'all'>(isExtensionServer ? 'current' : 'all')
  const [searching, setSearching] = useState(false)
  const [searchError, setSearchError] = useState<string | null>(null)
  const [results, setResults] = useState<ExtensionCatalogItem[]>([])
  const [hasSearched, setHasSearched] = useState(false)

  // Expanded item detail inside search drawer for episode/dub picking
  const [expandedKey, setExpandedKey] = useState<string | null>(null)
  const [detailLoading, setDetailLoading] = useState(false)
  const [loadedDetail, setLoadedDetail] = useState<ExtensionLoadedDetail | null>(null)
  const [detailDubFilter, setDetailDubFilter] = useState<string>('')

  useEffect(() => {
    setScope(activeServerId ? 'current' : 'all')
  }, [activeServerId])

  useEffect(() => {
    if (title && !hasSearched) setQuery(title)
  }, [title, hasSearched])

  const runSearch = async (rawQuery?: string, nextScope?: 'current' | 'all') => {
    const q = (rawQuery ?? query).trim()
    if (!q) return
    const targetScope = nextScope ?? scope
    setSearching(true)
    setSearchError(null)
    setHasSearched(true)
    setExpandedKey(null)
    setLoadedDetail(null)
    try {
      const useCurrent = targetScope === 'current' && Boolean(activeServerId)
      const res = await searchExtensionCatalog({
        q,
        source: useCurrent ? activeServerId : undefined,
        categories: useCurrent ? undefined : categories,
        includeBuiltins: true,
      })
      const flat = res.items?.length
        ? res.items
        : (res.sections ?? []).flatMap((sec) => sec.items)
      setResults(flat.slice(0, 36))
    } catch (err) {
      setSearchError(err instanceof Error ? err.message : 'Search failed')
      setResults([])
    } finally {
      setSearching(false)
    }
  }

  const handleToggleOpen = () => {
    const next = !searchOpen
    setSearchOpen(next)
    if (next && !hasSearched && title.trim()) {
      void runSearch(title, activeServerId ? 'current' : 'all')
    }
  }

  const handleLoadEpisodes = async (item: ExtensionCatalogItem) => {
    const key = `${item.serverId}::${item.url}`
    if (expandedKey === key) {
      setExpandedKey(null)
      return
    }
    setExpandedKey(key)
    setLoadedDetail(null)
    setDetailDubFilter('')
    setDetailLoading(true)
    try {
      const detail = await loadExtensionItemDetail({
        source: item.serverId,
        url: item.url,
        title: item.title,
        type: item.type,
        apiName: item.apiName,
      })
      setLoadedDetail(detail)
      const firstStatus = detail.dubStatuses?.find((d) => d && d !== 'None') || ''
      setDetailDubFilter(firstStatus)
    } catch (err) {
      setSearchError(err instanceof Error ? err.message : 'Failed to load episodes')
    } finally {
      setDetailLoading(false)
    }
  }

  const visibleMatches = matches.slice(0, 12)
  const filteredDetailEpisodes: ExtensionLoadedEpisode[] = loadedDetail
    ? loadedDetail.episodes.filter(
        (ep) =>
          !detailDubFilter ||
          !ep.dubStatus ||
          ep.dubStatus === 'None' ||
          ep.dubStatus.toLowerCase() === detailDubFilter.toLowerCase(),
      )
    : []

  return (
    <div className="space-y-3">
      {/* Resolved Status & Wrong-Stream Search Trigger */}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-2 text-xs">
          {matchedItem && (
            <span className="inline-flex items-center gap-1.5 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-2.5 py-1 text-[11px] font-medium text-emerald-300">
              <Sparkles className="size-3 shrink-0" />
              <span className="max-w-[260px] truncate">{matchedItem.title}</span>
              {matchedItem.episodeLabel && (
                <span className="opacity-75">· {matchedItem.episodeLabel}</span>
              )}
            </span>
          )}
        </div>
        <button
          type="button"
          onClick={handleToggleOpen}
          className={cn(
            'inline-flex items-center gap-1.5 rounded-full border px-3 py-1.5 text-xs font-semibold transition active:scale-95 disabled:opacity-45',
            searchOpen
              ? 'border-accent bg-accent/15 text-foreground'
              : 'border-border bg-card/70 text-muted hover:border-foreground/40 hover:text-foreground',
          )}
        >
          <Search className="size-3.5" />
          <span>Wrong show? Search / Switch Server</span>
          {searchOpen ? <ChevronUp className="size-3.5" /> : <ChevronDown className="size-3.5" />}
        </button>
      </div>

      {/* MovieBox-style Multi-Match Switcher ("more show matching name") */}
      {visibleMatches.length > 1 && onSelectMatch && (
        <div className="rounded-xl border border-border/70 bg-card/45 px-3 py-2.5">
          <div className="mb-1.5 flex items-center justify-between gap-2">
            <span className="flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-[0.18em] text-muted">
              <Sparkles className="size-3 text-accent" />
              Matching Shows on {activeServerName} ({matches.length})
            </span>
            <span className="text-[10px] text-muted">Pick if wrong season / version</span>
          </div>
          <div className="flex flex-wrap gap-1.5">
            {visibleMatches.map((cand) => {
              const isSelected = Boolean(cand.selected || (matchedItem?.url && matchedItem.url === cand.url))
              return (
                <button
                  key={`${cand.url}-${cand.apiName ?? ''}`}
                  type="button"
                  disabled={disabled}
                  onClick={() => onSelectMatch(cand)}
                  className={cn(
                    'inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-medium transition active:scale-95 disabled:opacity-45',
                    isSelected
                      ? 'border-accent bg-accent text-white font-semibold shadow-sm shadow-accent/25'
                      : 'border-border bg-card-2/80 text-muted hover:border-foreground/40 hover:text-foreground',
                  )}
                >
                  {isSelected && <Check className="size-3 shrink-0" />}
                  <span className="max-w-[230px] truncate">{cand.title}</span>
                  {(cand.year || cand.subtitleTag) && (
                    <span className="text-[10px] opacity-70">
                      {[cand.year, cand.subtitleTag].filter(Boolean).join(' · ')}
                    </span>
                  )}
                </button>
              )
            })}
          </div>
        </div>
      )}

      {/* MovieBox-style Audio / Dub Stream Channels */}
      {dubs.length > 0 && onSelectDub && (
        <div className="rounded-xl border border-border/70 bg-card/45 px-3 py-2.5">
          <div className="mb-1.5 flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-[0.18em] text-muted">
            <Headphones className="size-3 text-accent" />
            Audio / Language Streams ({dubs.length})
          </div>
          <div className="flex flex-wrap gap-1.5">
            {dubs.map((d) => {
              const active = Boolean(activeDubId ? activeDubId === d.id : d.selected)
              return (
                <button
                  key={d.id}
                  type="button"
                  disabled={disabled}
                  onClick={() => onSelectDub(d.id)}
                  className={cn(
                    'inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-semibold transition active:scale-95 disabled:opacity-45',
                    active
                      ? 'border-white bg-white text-black'
                      : 'border-border bg-card-2/80 text-muted hover:border-foreground/40 hover:text-foreground',
                  )}
                >
                  {active && <Check className="size-3 shrink-0" />}
                  <span>{d.label}</span>
                </button>
              )
            })}
          </div>
        </div>
      )}

      {/* Extracted Streams / Mirrors / Qualities Strip */}
      {streams.length > 1 && onSelectStreamIdx && (
        <div className="rounded-xl border border-border/70 bg-card/45 px-3 py-2.5">
          <div className="mb-1.5 flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-[0.18em] text-muted">
            <Layers className="size-3 text-accent" />
            Streams / Mirrors ({streams.length})
          </div>
          <div className="flex flex-wrap gap-1.5">
            {streams.map((st, idx) => {
              const active = idx === activeStreamIdx
              return (
                <button
                  key={`${st.url}-${idx}`}
                  type="button"
                  disabled={disabled}
                  onClick={() => onSelectStreamIdx(idx)}
                  className={cn(
                    'inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-semibold transition active:scale-95 disabled:opacity-45',
                    active
                      ? 'border-accent bg-accent/15 text-accent ring-1 ring-accent/40'
                      : 'border-border bg-card-2/80 text-muted hover:border-foreground/40 hover:text-foreground',
                  )}
                >
                  <span>{st.label}</span>
                  {st.audioLang && !st.label.toLowerCase().includes(st.audioLang.toLowerCase()) && (
                    <span className="rounded bg-white/10 px-1.5 py-0.2 text-[10px] font-bold uppercase">
                      {st.audioLang}
                    </span>
                  )}
                  {st.format && (
                    <span className="text-[10px] opacity-65 uppercase">{st.format}</span>
                  )}
                </button>
              )
            })}
          </div>
        </div>
      )}

      {/* Direct In-Player Search Drawer */}
      {searchOpen && (
        <div className="rounded-2xl border border-accent/35 bg-card/95 p-3.5 shadow-xl shadow-black/40 backdrop-blur-md">
          <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-border/60">
            <div>
              <h4 className="font-display text-sm font-bold text-foreground">
                Search Extension Directly
              </h4>
              <p className="text-[11px] text-muted">
                Wrong show or season? Search manually and pick the exact title or episode to play here.
              </p>
            </div>
            <button
              type="button"
              onClick={() => setSearchOpen(false)}
              className="rounded-full p-1.5 text-muted hover:bg-card-2 hover:text-foreground"
              aria-label="Close search"
            >
              <X className="size-4" />
            </button>
          </div>

          <form
            onSubmit={(e) => {
              e.preventDefault()
              void runSearch()
            }}
            className="mt-3 flex flex-wrap items-center gap-2"
          >
            <div className="relative flex-1 min-w-[200px]">
              <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted" />
              <input
                type="text"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Type exact show / arc title (e.g. Christmas Showdown, Hindi)..."
                className="h-9 w-full rounded-xl border border-border bg-bg pl-9 pr-3 text-xs text-foreground placeholder:text-muted/60 focus:border-accent focus:outline-none"
              />
            </div>

            {activeServerId && (
              <div className="inline-flex rounded-xl border border-border bg-bg p-0.5 text-[11px] font-semibold">
                <button
                  type="button"
                  onClick={() => {
                    setScope('current')
                    if (query.trim()) void runSearch(query, 'current')
                  }}
                  className={cn(
                    'rounded-lg px-2.5 py-1 transition',
                    scope === 'current' ? 'bg-accent text-white' : 'text-muted hover:text-foreground',
                  )}
                >
                  {activeServerName}
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setScope('all')
                    if (query.trim()) void runSearch(query, 'all')
                  }}
                  className={cn(
                    'rounded-lg px-2.5 py-1 transition',
                    scope === 'all' ? 'bg-accent text-white' : 'text-muted hover:text-foreground',
                  )}
                >
                  All Servers
                </button>
              </div>
            )}

            <button
              type="submit"
              disabled={searching || !query.trim()}
              className="inline-flex h-9 items-center gap-1.5 rounded-xl bg-accent px-4 text-xs font-bold text-white transition hover:brightness-110 active:scale-95 disabled:opacity-50"
            >
              {searching ? <Loader2 className="size-3.5 animate-spin" /> : <Search className="size-3.5" />}
              Search
            </button>
          </form>

          {searchError && (
            <p className="mt-2.5 text-xs text-amber-400">{searchError}</p>
          )}

          <div className="mt-3 max-h-80 space-y-2 overflow-y-auto pr-1">
            {searching ? (
              <div className="flex items-center justify-center gap-2 py-8 text-xs text-muted">
                <Loader2 className="size-4 animate-spin text-accent" />
                Searching {scope === 'current' && activeServerId ? activeServerName : 'all servers & extensions'}…
              </div>
            ) : hasSearched && results.length === 0 ? (
              <div className="py-6 text-center text-xs text-muted">
                No results found for &ldquo;{query}&rdquo;. Try another keyword or switch to &ldquo;All Servers&rdquo;.
              </div>
            ) : (
              results.map((item) => {
                const itemKey = `${item.serverId}::${item.url}`
                const isExpanded = expandedKey === itemKey
                return (
                  <div
                    key={itemKey}
                    className="rounded-xl border border-border/70 bg-bg/70 p-2.5"
                  >
                    <div className="flex items-center gap-3">
                      {item.posterUrl ? (
                        <img
                          src={item.posterUrl}
                          alt={item.title}
                          className="h-14 w-10 shrink-0 rounded-lg object-cover bg-card"
                        />
                      ) : (
                        <div className="grid h-14 w-10 shrink-0 place-items-center rounded-lg bg-card text-[10px] font-bold text-muted">
                          {item.type?.toUpperCase() || 'TV'}
                        </div>
                      )}
                      <div className="min-w-0 flex-1">
                        <p className="truncate text-xs font-bold text-foreground">
                          {item.title}
                        </p>
                        <div className="mt-0.5 flex flex-wrap items-center gap-1.5 text-[10px] text-muted">
                          <span className="rounded bg-card-2 px-1.5 py-0.5 font-semibold text-foreground/85">
                            {item.pluginName}
                          </span>
                          {item.year && <span>{item.year}</span>}
                          {item.type && <span className="uppercase">{item.type}</span>}
                          {item.subtitleTag && <span>· {item.subtitleTag}</span>}
                          {item.qualityTag && <span>· {item.qualityTag}</span>}
                        </div>
                      </div>
                      <div className="flex shrink-0 items-center gap-1.5">
                        <button
                          type="button"
                          onClick={() => void handleLoadEpisodes(item)}
                          className="rounded-lg border border-border bg-card-2 px-2.5 py-1.5 text-[11px] font-semibold text-foreground hover:border-foreground/40"
                        >
                          {isExpanded ? 'Hide Eps' : 'Pick Ep'}
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            onSelectDirectPick({
                              serverId: item.serverId,
                              itemUrl: item.url,
                              apiName: item.apiName,
                              title: item.title,
                              episode: currentEpisode,
                              season: currentSeason,
                            })
                            setSearchOpen(false)
                          }}
                          className="inline-flex items-center gap-1 rounded-lg bg-white px-3 py-1.5 text-[11px] font-bold text-black hover:bg-white/90"
                        >
                          <Play className="size-3 fill-current" />
                          Play Ep {currentEpisode}
                        </button>
                      </div>
                    </div>

                    {isExpanded && (
                      <div className="mt-2.5 border-t border-border/50 pt-2.5">
                        {detailLoading ? (
                          <div className="flex items-center gap-2 py-2 text-[11px] text-muted">
                            <Loader2 className="size-3.5 animate-spin text-accent" />
                            Loading episodes &amp; audio tracks…
                          </div>
                        ) : loadedDetail ? (
                          <div className="space-y-2">
                            {loadedDetail.dubStatuses?.filter((d) => d && d !== 'None').length > 0 && (
                              <div className="flex flex-wrap items-center gap-1">
                                <span className="text-[10px] font-semibold text-muted mr-1">Audio:</span>
                                {loadedDetail.dubStatuses
                                  .filter((d) => d && d !== 'None')
                                  .map((st) => (
                                    <button
                                      key={st}
                                      type="button"
                                      onClick={() => setDetailDubFilter(st)}
                                      className={cn(
                                        'rounded-full px-2.5 py-0.5 text-[10px] font-semibold',
                                        detailDubFilter.toLowerCase() === st.toLowerCase()
                                          ? 'bg-accent text-white'
                                          : 'border border-border bg-card text-muted hover:text-foreground',
                                      )}
                                    >
                                      {st}
                                    </button>
                                  ))}
                              </div>
                            )}

                            {filteredDetailEpisodes.length > 0 ? (
                              <div className="flex max-h-36 flex-wrap gap-1.5 overflow-y-auto">
                                {filteredDetailEpisodes.map((ep, idx) => (
                                  <button
                                    key={`${ep.data}-${idx}`}
                                    type="button"
                                    onClick={() => {
                                      onSelectDirectPick({
                                        serverId: item.serverId,
                                        itemUrl: item.url,
                                        apiName: loadedDetail.apiName || item.apiName,
                                        title: loadedDetail.title || item.title,
                                        episode: ep.episode || idx + 1,
                                        season: ep.season || 1,
                                        epData: ep.data,
                                        dubStatus: ep.dubStatus && ep.dubStatus !== 'None' ? ep.dubStatus : undefined,
                                      })
                                      setSearchOpen(false)
                                    }}
                                    className="rounded-lg border border-border bg-card-2 px-2.5 py-1 text-[11px] font-semibold text-foreground hover:border-accent hover:bg-accent/15"
                                    title={ep.name || undefined}
                                  >
                                    {ep.season > 1 ? `S${ep.season} ` : ''}Ep {ep.episode}
                                    {ep.dubStatus && ep.dubStatus !== 'None' ? ` (${ep.dubStatus})` : ''}
                                  </button>
                                ))}
                              </div>
                            ) : (
                              <button
                                type="button"
                                onClick={() => {
                                  onSelectDirectPick({
                                    serverId: item.serverId,
                                    itemUrl: item.url,
                                    apiName: loadedDetail.apiName || item.apiName,
                                    title: loadedDetail.title || item.title,
                                    epData: loadedDetail.directMovieDataUrl || loadedDetail.url,
                                  })
                                  setSearchOpen(false)
                                }}
                                className="inline-flex items-center gap-1.5 rounded-lg bg-accent px-3 py-1.5 text-[11px] font-bold text-white"
                              >
                                <Play className="size-3 fill-current" />
                                Play Movie / Stream
                              </button>
                            )}
                          </div>
                        ) : null}
                      </div>
                    )}
                  </div>
                )
              })
            )}
          </div>
        </div>
      )}
    </div>
  )
}
