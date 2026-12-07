import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import {
  ArrowLeft,
  Clock,
  ExternalLink,
  Film,
  Loader2,
  Play,
  RefreshCw,
  Search,
  Server,
  Sparkles,
  Star,
  Tv,
} from 'lucide-react'
import { cn } from '../lib/utils'
import {
  cacheExtensionDetail,
  extensionItemHref,
  extensionWatchHref,
  loadExtensionItemDetail,
  type ExtensionLoadedDetail,
  type ExtensionLoadedEpisode,
} from '../services/extensions'

export function ExtensionDetailsPage() {
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()

  const source = searchParams.get('source') || ''
  const itemUrl = searchParams.get('url') || ''
  const titleHint = searchParams.get('title') || ''
  const typeHint = searchParams.get('type') || 'movie'
  const apiNameHint = searchParams.get('apiName') || ''
  const posterHint = searchParams.get('poster') || ''
  const pluginNameHint = searchParams.get('pluginName') || ''

  const [detail, setDetail] = useState<ExtensionLoadedDetail | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const [selectedDub, setSelectedDub] = useState<string>('')
  const [selectedSeason, setSelectedSeason] = useState<number>(1)

  const pageTitle = detail?.title || titleHint || 'Extension Details'
  useEffect(() => {
    document.title = `${pageTitle} — Zenkai`
  }, [pageTitle])

  const loadDetail = useCallback(async () => {
    if (!source || !itemUrl) {
      setError('Missing extension source or item URL.')
      setLoading(false)
      return
    }
    setLoading(true)
    setError(null)
    try {
      const data = await loadExtensionItemDetail({
        source,
        url: itemUrl,
        title: titleHint,
        type: typeHint,
        apiName: apiNameHint,
      })
      cacheExtensionDetail(data)
      setDetail(data)
      if (data.dubStatuses?.length) {
        setSelectedDub(data.dubStatuses[0])
      }
      if (data.episodes?.length) {
        const seasons = Array.from(new Set(data.episodes.map((ep) => ep.season || 1))).sort((a, b) => a - b)
        setSelectedSeason(seasons[0] ?? 1)
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not load item from extension')
    } finally {
      setLoading(false)
    }
  }, [source, itemUrl, titleHint, typeHint, apiNameHint])

  useEffect(() => {
    setDetail(null)
    void loadDetail()
  }, [loadDetail])

  const seasons = useMemo(() => {
    if (!detail?.episodes?.length) return []
    return Array.from(new Set(detail.episodes.map((ep) => ep.season || 1))).sort((a, b) => a - b)
  }, [detail])

  const filteredEpisodes = useMemo(() => {
    if (!detail?.episodes?.length) return []
    return detail.episodes.filter((ep) => {
      const matchSeason = seasons.length <= 1 || (ep.season || 1) === selectedSeason
      const matchDub =
        !selectedDub ||
        !ep.dubStatus ||
        ep.dubStatus.toLowerCase() === selectedDub.toLowerCase()
      return matchSeason && matchDub
    })
  }, [detail, seasons.length, selectedSeason, selectedDub])

  const openWatchPage = useCallback(
    (ep: ExtensionLoadedEpisode | null) => {
      if (!detail) return
      cacheExtensionDetail(detail)
      navigate(
        extensionWatchHref({
          source: detail.serverId || source,
          url: detail.url || itemUrl,
          title: detail.title,
          type: detail.type,
          apiName: detail.apiName || apiNameHint,
          poster: detail.posterUrl || posterHint,
          pluginName: detail.pluginName || pluginNameHint,
          s: ep?.season ?? selectedSeason,
          e: ep?.episode ?? 1,
          dub: ep?.dubStatus || selectedDub || undefined,
          data: ep?.data || detail.directMovieDataUrl || undefined,
        }),
      )
    },
    [detail, source, itemUrl, apiNameHint, posterHint, pluginNameHint, selectedSeason, selectedDub, navigate],
  )

  const poster = detail?.posterUrl || posterHint
  const backdrop = detail?.backdropUrl || poster
  const isSeries = (detail?.episodes?.length ?? 0) > 0 || detail?.type === 'tv' || detail?.type === 'anime'

  if (loading) {
    return (
      <div className="mx-auto max-w-6xl px-4 py-12 sm:px-6 lg:px-8">
        <div className="flex items-center gap-3 text-sm text-muted-foreground">
          <Loader2 className="h-4 w-4 animate-spin text-primary" />
          Loading details from {pluginNameHint || source || 'extension'}...
        </div>
        <div className="mt-6 grid gap-6 md:grid-cols-[220px_1fr]">
          <div className="aspect-[2/3] animate-pulse rounded-2xl bg-card" />
          <div className="space-y-4">
            <div className="h-9 w-2/3 animate-pulse rounded-lg bg-card" />
            <div className="h-4 w-1/3 animate-pulse rounded bg-card" />
            <div className="h-24 w-full animate-pulse rounded-xl bg-card" />
          </div>
        </div>
      </div>
    )
  }

  if (error || !detail) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-16 text-center sm:px-6">
        <div className="rounded-3xl border border-border bg-card/70 p-8 backdrop-blur">
          <Server className="mx-auto h-10 w-10 text-muted-foreground" />
          <h1 className="mt-4 font-display text-xl font-bold text-foreground">
            Could not load extension item
          </h1>
          <p className="mt-2 text-sm text-muted-foreground">{error || 'No details returned.'}</p>
          <div className="mt-6 flex flex-wrap items-center justify-center gap-3">
            <button
              onClick={() => void loadDetail()}
              className="inline-flex items-center gap-2 rounded-full bg-white px-5 py-2 text-xs font-bold text-black hover:bg-white/90"
            >
              <RefreshCw className="h-3.5 w-3.5" />
              Retry
            </button>
            <button
              onClick={() => navigate(-1)}
              className="inline-flex items-center gap-2 rounded-full border border-border bg-secondary/50 px-5 py-2 text-xs font-semibold text-foreground hover:bg-secondary"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              Go Back
            </button>
          </div>
        </div>
      </div>
    )
  }

  return (
    <div className="min-h-screen pb-24">
      {/* Hero Banner */}
      <div className="relative overflow-hidden border-b border-border/50 bg-background">
        {backdrop && (
          <img
            src={backdrop}
            alt=""
            className="pointer-events-none absolute inset-0 h-full w-full object-cover opacity-25 blur-sm"
          />
        )}
        <div className="pointer-events-none absolute inset-0 bg-gradient-to-t from-background via-background/85 to-background/40" />

        <div className="relative mx-auto max-w-6xl px-4 pb-8 pt-6 sm:px-6 lg:px-8">
          <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
            <button
              onClick={() => navigate(-1)}
              className="inline-flex items-center gap-1.5 rounded-full border border-border/80 bg-card/70 px-3.5 py-1.5 text-xs font-medium text-foreground backdrop-blur hover:bg-card"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              Back
            </button>

            <div className="flex flex-wrap items-center gap-2">
              <Link
                to={`/browse?tab=extensions&source=${encodeURIComponent(detail.serverId || source)}`}
                className="inline-flex items-center gap-1.5 rounded-full border border-primary/30 bg-primary/10 px-3 py-1 text-xs font-semibold text-primary hover:bg-primary/20"
              >
                <Sparkles className="h-3 w-3" />
                {detail.pluginName || pluginNameHint || detail.serverId || source}
              </Link>
              <Link
                to={`/browse?tab=extensions&q=${encodeURIComponent(detail.title)}`}
                className="inline-flex items-center gap-1.5 rounded-full border border-border bg-card/80 px-3 py-1 text-xs font-medium text-muted-foreground hover:text-foreground"
              >
                <Search className="h-3 w-3" />
                Compare Extensions
              </Link>
              {detail.tmdbIdHint && (
                <Link
                  to={`/movies/${detail.type === 'tv' ? 'tv' : 'movie'}/${detail.tmdbIdHint}`}
                  className="inline-flex items-center gap-1.5 rounded-full border border-border bg-card/80 px-3 py-1 text-xs font-medium text-muted-foreground hover:text-foreground"
                >
                  Open Native Page
                  <ExternalLink className="h-3 w-3" />
                </Link>
              )}
            </div>
          </div>

          <div className="grid gap-6 md:grid-cols-[200px_1fr] lg:gap-8">
            <div className="mx-auto w-44 shrink-0 md:mx-0 md:w-full">
              <div className="aspect-[2/3] overflow-hidden rounded-2xl border border-white/10 bg-card shadow-2xl">
                {poster ? (
                  <img
                    src={poster}
                    alt={detail.title}
                    className="h-full w-full object-cover"
                  />
                ) : (
                  <div className="flex h-full w-full items-center justify-center text-muted-foreground">
                    {isSeries ? <Tv className="h-10 w-10" /> : <Film className="h-10 w-10" />}
                  </div>
                )}
              </div>
            </div>

            <div className="flex flex-col justify-end">
              <div className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
                <span className="rounded-md bg-white/10 px-2 py-0.5 font-semibold uppercase tracking-wider text-foreground">
                  {detail.type || 'movie'}
                </span>
                {detail.year && <span>{detail.year}</span>}
                {detail.rating != null && detail.rating > 0 && (
                  <span className="inline-flex items-center gap-1 text-amber-400 font-medium">
                    <Star className="h-3.5 w-3.5 fill-amber-400" />
                    {detail.rating.toFixed(1)}
                  </span>
                )}
                {detail.runtimeMinutes != null && detail.runtimeMinutes > 0 && (
                  <span className="inline-flex items-center gap-1">
                    <Clock className="h-3.5 w-3.5" />
                    {detail.runtimeMinutes}m
                  </span>
                )}
              </div>

              <h1 className="mt-2 font-display text-2xl font-bold tracking-tight text-foreground sm:text-4xl">
                {detail.title}
              </h1>

              {detail.tags?.length > 0 && (
                <div className="mt-3 flex flex-wrap gap-1.5">
                  {detail.tags.slice(0, 8).map((tag) => (
                    <span
                      key={tag}
                      className="rounded-full border border-border/70 bg-secondary/40 px-2.5 py-0.5 text-[11px] font-medium text-muted-foreground"
                    >
                      {tag}
                    </span>
                  ))}
                </div>
              )}

              {detail.plot && (
                <p className="mt-4 max-w-3xl text-sm leading-relaxed text-muted-foreground">
                  {detail.plot}
                </p>
              )}

              <div className="mt-6 flex flex-wrap items-center gap-3">
                <button
                  onClick={() => {
                    const firstEp = filteredEpisodes[0] || detail.episodes?.[0] || null
                    openWatchPage(firstEp)
                  }}
                  className="inline-flex items-center gap-2 rounded-full bg-white px-6 py-2.5 text-sm font-bold text-black shadow-lg transition hover:bg-white/90 active:scale-95"
                >
                  <Play className="h-4 w-4 fill-black" />
                  {isSeries && filteredEpisodes.length > 0
                    ? `Watch S${filteredEpisodes[0].season || 1} · E${filteredEpisodes[0].episode || 1}`
                    : 'Watch Now'}
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Episodes / Seasons */}
      {detail.episodes.length > 0 && (
        <div className="mx-auto mt-10 max-w-6xl px-4 sm:px-6 lg:px-8">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <h2 className="font-display text-lg font-bold text-foreground">
              Episodes ({filteredEpisodes.length})
            </h2>

            <div className="flex flex-wrap items-center gap-2">
              {detail.dubStatuses?.length > 1 && (
                <div className="flex rounded-full border border-border bg-card p-0.5">
                  {detail.dubStatuses.map((dub) => (
                    <button
                      key={dub}
                      onClick={() => setSelectedDub(dub)}
                      className={cn(
                        'rounded-full px-3 py-1 text-xs font-medium transition',
                        selectedDub === dub
                          ? 'bg-white text-black font-bold'
                          : 'text-muted-foreground hover:text-foreground',
                      )}
                    >
                      {dub}
                    </button>
                  ))}
                </div>
              )}

              {seasons.length > 1 && (
                <div className="flex flex-wrap gap-1.5">
                  {seasons.map((s) => (
                    <button
                      key={s}
                      onClick={() => setSelectedSeason(s)}
                      className={cn(
                        'rounded-full px-3.5 py-1 text-xs font-semibold transition',
                        selectedSeason === s
                          ? 'bg-primary text-primary-foreground'
                          : 'border border-border bg-card/70 text-muted-foreground hover:text-foreground',
                      )}
                    >
                      Season {s}
                    </button>
                  ))}
                </div>
              )}
            </div>
          </div>

          <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {filteredEpisodes.map((ep, idx) => (
              <button
                key={`${ep.season}-${ep.episode}-${idx}`}
                onClick={() => openWatchPage(ep)}
                className="group flex items-center gap-3 rounded-xl border border-border/70 bg-card/60 p-2.5 text-left transition hover:border-border hover:bg-card"
              >
                <div className="relative h-16 w-28 shrink-0 overflow-hidden rounded-lg bg-muted">
                  {ep.posterUrl || poster ? (
                    <img
                      src={ep.posterUrl || poster}
                      alt={ep.name}
                      loading="lazy"
                      className="h-full w-full object-cover transition group-hover:scale-105"
                    />
                  ) : (
                    <div className="flex h-full w-full items-center justify-center text-muted-foreground">
                      <Play className="h-4 w-4" />
                    </div>
                  )}
                  <div className="absolute bottom-1 left-1 rounded bg-black/75 px-1.5 py-0.5 text-[10px] font-bold text-white">
                    S{ep.season || 1}·E{ep.episode || idx + 1}
                  </div>
                </div>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-semibold text-foreground">
                    {ep.name || `Episode ${ep.episode || idx + 1}`}
                  </p>
                  {ep.overview && (
                    <p className="mt-0.5 line-clamp-2 text-xs text-muted-foreground">
                      {ep.overview}
                    </p>
                  )}
                  {ep.runtime != null && ep.runtime > 0 && (
                    <p className="mt-1 text-[11px] text-muted-foreground">{ep.runtime}m</p>
                  )}
                </div>
              </button>
            ))}
          </div>
        </div>
      )}

      {/* Recommendations */}
      {detail.recommendations.length > 0 && (
        <div className="mx-auto mt-12 max-w-6xl px-4 sm:px-6 lg:px-8">
          <h2 className="font-display text-lg font-bold text-foreground">More Like This</h2>
          <div className="mt-4 grid grid-cols-2 gap-4 sm:grid-cols-4 md:grid-cols-6">
            {detail.recommendations.slice(0, 12).map((rec, idx) => (
              <Link
                key={`${rec.url}-${idx}`}
                to={extensionItemHref(rec)}
                className="group overflow-hidden rounded-xl border border-border/60 bg-card/50 transition hover:border-border"
              >
                <div className="aspect-[2/3] overflow-hidden bg-muted">
                  {rec.posterUrl && (
                    <img
                      src={rec.posterUrl}
                      alt={rec.title}
                      loading="lazy"
                      className="h-full w-full object-cover transition duration-300 group-hover:scale-105"
                    />
                  )}
                </div>
                <div className="p-2">
                  <p className="truncate text-xs font-semibold text-foreground">{rec.title}</p>
                  {rec.year && <p className="text-[11px] text-muted-foreground">{rec.year}</p>}
                </div>
              </Link>
            ))}
          </div>
        </div>
      )}
    </div>
  )
}

export default ExtensionDetailsPage
