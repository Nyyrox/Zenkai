import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import {
  ChevronLeft,
  ChevronRight,
  Download,
  ExternalLink,
  Loader2,
  Play,
  RefreshCw,
  Search,
  Sparkles,
  TriangleAlert,
} from 'lucide-react'
import CinePlayer, { type PlayerServer } from '../components/CinePlayer'
import { PlayerStreamTools, type PlayerDirectPick } from '../components/PlayerStreamTools'
import { downloadMedia } from '../lib/download'
import { toast } from '../lib/toast'
import { cn } from '../lib/utils'
import {
  buildExtensionDownloadName,
  cacheExtensionDetail,
  extensionItemHref,
  extensionWatchHref,
  fetchExtensionSources,
  getCachedExtensionDetail,
  loadExtensionItemDetail,
  loadExtensionItemLinks,
  resolvePlayableExtensionUrl,
  searchExtensionCatalog,
  type ExtensionLoadedDetail,
  type ExtensionLoadedEpisode,
  type ExtensionSourceInfo,
  type ExtensionStreamOption,
  type ExtensionSubtitleOption,
} from '../services/extensions'

const pill = 'rounded-full border px-4 py-2 text-sm font-semibold transition active:scale-95'

export function ExtensionWatchPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const navigate = useNavigate()

  const source = searchParams.get('source') || ''
  const itemUrl = searchParams.get('url') || ''
  const titleHint = searchParams.get('title') || ''
  const typeHint = searchParams.get('type') || 'movie'
  const apiNameHint = searchParams.get('apiName') || ''
  const posterHint = searchParams.get('poster') || ''
  const pluginNameHint = searchParams.get('pluginName') || ''
  const seasonParam = Math.max(1, Number(searchParams.get('s')) || 1)
  const episodeParam = Math.max(1, Number(searchParams.get('e')) || 1)
  const dubParam = searchParams.get('dub') || ''
  const dataParam = searchParams.get('data') || ''

  const [detail, setDetail] = useState<ExtensionLoadedDetail | null>(() =>
    source && itemUrl ? getCachedExtensionDetail(source, itemUrl) : null,
  )
  const [detailLoading, setDetailLoading] = useState(false)
  const [detailError, setDetailError] = useState<string | null>(null)

  const [selectedDub, setSelectedDub] = useState<string>(dubParam)
  const [selectedSeason, setSelectedSeason] = useState<number>(seasonParam)

  const [linksLoading, setLinksLoading] = useState(false)
  const [linksError, setLinksError] = useState<string | null>(null)
  const [streams, setStreams] = useState<ExtensionStreamOption[]>([])
  const [subtitles, setSubtitles] = useState<ExtensionSubtitleOption[]>([])
  const [selectedStreamIdx, setSelectedStreamIdx] = useState(0)

  const [allSources, setAllSources] = useState<ExtensionSourceInfo[]>([])
  const [switchingSourceId, setSwitchingSourceId] = useState<string | null>(null)
  const [searchOpen, setSearchOpen] = useState(false)

  useEffect(() => {
    void fetchExtensionSources(true)
      .then((list) => setAllSources(list))
      .catch(() => {})
  }, [])

  // Load detail if not already cached or if source/url changed
  useEffect(() => {
    if (!source || !itemUrl) {
      setDetailError('Missing extension source or item URL.')
      return
    }
    const cached = getCachedExtensionDetail(source, itemUrl)
    if (cached) {
      setDetail(cached)
      setDetailError(null)
      setSelectedDub((prev) => dubParam || prev || cached.dubStatuses?.[0] || '')
      return
    }
    let cancelled = false
    setDetail(null)
    setDetailError(null)
    setDetailLoading(true)
    void loadExtensionItemDetail({
      source,
      url: itemUrl,
      title: titleHint,
      type: typeHint,
      apiName: apiNameHint,
    })
      .then((loaded) => {
        if (cancelled) return
        cacheExtensionDetail(loaded)
        setDetail(loaded)
        setSelectedDub((prev) => dubParam || prev || loaded.dubStatuses?.[0] || '')
      })
      .catch((err) => {
        if (cancelled) return
        setDetailError(err instanceof Error ? err.message : 'Failed to load item from extension')
      })
      .finally(() => {
        if (!cancelled) setDetailLoading(false)
      })
    return () => {
      cancelled = true
    }
  }, [source, itemUrl, titleHint, typeHint, apiNameHint, dubParam])

  useEffect(() => {
    if (dubParam) setSelectedDub(dubParam)
  }, [dubParam])

  useEffect(() => {
    setSelectedSeason(seasonParam)
  }, [seasonParam])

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

  const activeEpisode = useMemo<ExtensionLoadedEpisode | null>(() => {
    if (!detail?.episodes?.length) return null
    if (dataParam) {
      const byData = detail.episodes.find((ep) => ep.data === dataParam)
      if (byData) return byData
    }
    const exactMatch = filteredEpisodes.find(
      (ep) => (ep.season || 1) === seasonParam && (ep.episode || 1) === episodeParam,
    )
    if (exactMatch) return exactMatch
    const anyDubMatch = detail.episodes.find(
      (ep) => (ep.season || 1) === seasonParam && (ep.episode || 1) === episodeParam,
    )
    return anyDubMatch || filteredEpisodes[0] || detail.episodes[0] || null
  }, [detail, dataParam, filteredEpisodes, seasonParam, episodeParam])

  const isSeries = (detail?.episodes?.length ?? 0) > 0 || detail?.type === 'tv' || detail?.type === 'anime'
  const showTitle = detail?.title || titleHint || 'Extension Stream'
  const activePluginName = detail?.pluginName || pluginNameHint || source
  const poster = detail?.posterUrl || posterHint || ''
  const backdrop = detail?.backdropUrl || poster

  useEffect(() => {
    const epTag = isSeries && activeEpisode ? ` S${activeEpisode.season || 1}·E${activeEpisode.episode || 1}` : ''
    document.title = `${showTitle}${epTag} — Zenkai`
  }, [showTitle, isSeries, activeEpisode])

  const lastExtractKeyRef = useRef<string>('')

  const runExtract = useCallback(
    async (force = false) => {
      const dataTarget = dataParam || activeEpisode?.data || detail?.directMovieDataUrl || detail?.url || itemUrl
      if (!source || !dataTarget) return
      const key = `${source}::${dataTarget}`
      if (!force && lastExtractKeyRef.current === key) return
      lastExtractKeyRef.current = key

      setLinksLoading(true)
      setLinksError(null)
      setStreams([])
      setSubtitles([])
      setSelectedStreamIdx(0)

      try {
        const res = await loadExtensionItemLinks({
          source: detail?.serverId || source,
          data: dataTarget,
          apiName: detail?.apiName || apiNameHint,
          tmdbId: detail?.tmdbIdHint,
          type: detail?.type || typeHint,
          s: activeEpisode?.season ?? seasonParam,
          e: activeEpisode?.episode ?? episodeParam,
          title: showTitle,
        })
        if (!res.streams || res.streams.length === 0) {
          setLinksError(res.error || `${activePluginName} found no playable streams for this item.`)
          return
        }
        setStreams(res.streams)
        setSubtitles(res.subtitles || [])
        setSelectedStreamIdx(0)
      } catch (err) {
        setLinksError(err instanceof Error ? err.message : 'Failed to extract stream links')
      } finally {
        setLinksLoading(false)
      }
    },
    [
      dataParam,
      activeEpisode,
      detail,
      itemUrl,
      source,
      apiNameHint,
      typeHint,
      seasonParam,
      episodeParam,
      showTitle,
      activePluginName,
    ],
  )

  useEffect(() => {
    // Wait until either detail loaded or explicit direct data param exists
    if (!source || !itemUrl) return
    if (!detail && detailLoading && !dataParam) return
    void runExtract(false)
  }, [source, itemUrl, detail, detailLoading, dataParam, runExtract])

  const activeStream = streams[selectedStreamIdx] ?? streams[0] ?? null
  const activeStreamUrl = resolvePlayableExtensionUrl(activeStream?.streamUrl)
  const fallbackStreamUrl =
    streams.length > 1
      ? resolvePlayableExtensionUrl(streams[(selectedStreamIdx + 1) % streams.length]?.streamUrl)
      : ''

  const currentEpIndex = useMemo(() => {
    if (!activeEpisode || !filteredEpisodes.length) return -1
    return filteredEpisodes.findIndex(
      (e) => e.season === activeEpisode.season && e.episode === activeEpisode.episode && e.data === activeEpisode.data,
    )
  }, [activeEpisode, filteredEpisodes])

  const hasPrevEpisode = currentEpIndex > 0
  const hasNextEpisode = currentEpIndex >= 0 && currentEpIndex < filteredEpisodes.length - 1

  const goToEpisode = useCallback(
    (ep: ExtensionLoadedEpisode) => {
      const next = new URLSearchParams(searchParams)
      next.set('s', String(ep.season || 1))
      next.set('e', String(ep.episode || 1))
      if (ep.dubStatus) next.set('dub', ep.dubStatus)
      if (ep.data) next.set('data', ep.data)
      setSearchParams(next, { replace: true })
    },
    [searchParams, setSearchParams],
  )

  const handleSwitchExtensionServer = useCallback(
    async (targetServerId: string) => {
      if (!targetServerId || targetServerId === source || switchingSourceId) return
      const srcInfo = allSources.find((x) => x.serverId === targetServerId)
      const label = srcInfo?.name || targetServerId
      setSwitchingSourceId(targetServerId)
      try {
        const searchRes = await searchExtensionCatalog({
          q: showTitle,
          source: targetServerId,
          includeBuiltins: true,
        })
        const hits = [
          ...(searchRes.items ?? []),
          ...((searchRes.sections ?? []).flatMap((sec) => sec.items) ?? []),
        ]
        if (!hits.length) {
          toast(`"${showTitle}" not found on ${label}`, 'info')
          return
        }
        const normalizeTitle = (raw: string) =>
          raw
            .normalize('NFKD')
            .replace(/[\u0300-\u036f]/g, '')
            .toLowerCase()
            .replace(/uu/g, 'u')
            .replace(/ou/g, 'o')
            .replace(/[^a-z0-9]+/g, ' ')
            .trim()
        const normTarget = normalizeTitle(showTitle)
        const targetWords = normTarget.split(/\s+/).filter((w) => w.length >= 3)
        const queryIsMovie = /\b(movie|film|ova|special|road)\b/i.test(normTarget) || (!isSeries && typeHint === 'movie')

        const scored = hits
          .map((h) => {
            const normCand = normalizeTitle(h.title)
            let score = 0
            if (normCand === normTarget) score += 100
            else if (normCand.includes(normTarget) || normTarget.includes(normCand)) score += 60
            else {
              const matchedWords = targetWords.filter((w) => normCand.includes(w)).length
              score += matchedWords * 15 - Math.abs(normCand.length - normTarget.length) * 0.2
            }
            const candLooksMovie = /\b(movie|film|ova|special|road|battle|chronicles)\b/i.test(normCand)
            if (isSeries && !queryIsMovie && candLooksMovie) score -= 50
            if (queryIsMovie && candLooksMovie) score += 25
            return { h, score }
          })
          .sort((a, b) => b.score - a.score)

        const best = scored[0]?.h || hits[0]

        if (best.url.startsWith('tmdb://') && best.tmdbIdHint) {
          const mType = best.type === 'tv' ? 'tv' : 'movie'
          navigate(
            `/movies/watch/${mType}/${best.tmdbIdHint}?p=${encodeURIComponent(best.serverId)}&s=${seasonParam}&e=${episodeParam}`,
          )
          return
        }
        lastExtractKeyRef.current = ''
        toast(`Switched to ${label}`, 'success')
        navigate(
          extensionWatchHref({
            source: best.serverId,
            url: best.url,
            title: best.title,
            type: best.type,
            apiName: best.apiName,
            poster: best.posterUrl || poster,
            pluginName: best.pluginName || label,
            s: activeEpisode?.season ?? seasonParam,
            e: activeEpisode?.episode ?? episodeParam,
          }),
          { replace: true },
        )
      } catch (err) {
        toast(`Failed switching to ${label}: ${err instanceof Error ? err.message : 'Error'}`, 'error')
      } finally {
        setSwitchingSourceId(null)
      }
    },
    [
      source,
      switchingSourceId,
      allSources,
      showTitle,
      seasonParam,
      episodeParam,
      navigate,
      poster,
      activeEpisode,
    ],
  )

  const handleTriggerDownload = useCallback(() => {
    if (!activeStream) {
      toast('Load a stream first before downloading.', 'error')
      return
    }
    downloadMedia({
      url: resolvePlayableExtensionUrl(activeStream.downloadUrl || activeStream.streamUrl),
      rawUrl: activeStream.streamUrl,
      filename: buildExtensionDownloadName(showTitle, activeEpisode, activeStream.quality, activeStream.format),
    })
  }, [activeStream, showTitle, activeEpisode])

  const detailsHref = useMemo(() => {
    if (detail) {
      return extensionItemHref({
        serverId: detail.serverId || source,
        pluginName: detail.pluginName || pluginNameHint,
        title: detail.title,
        url: detail.url || itemUrl,
        posterUrl: detail.posterUrl || poster,
        year: detail.year,
        type: detail.type,
        subtitleTag: '',
        qualityTag: '',
        scoreText: null,
        isHorizontal: false,
        tmdbIdHint: detail.tmdbIdHint,
        imdbIdHint: detail.imdbIdHint,
        apiName: detail.apiName || apiNameHint,
      })
    }
    const p = new URLSearchParams({ source, url: itemUrl })
    if (showTitle) p.set('title', showTitle)
    if (typeHint) p.set('type', typeHint)
    if (apiNameHint) p.set('apiName', apiNameHint)
    if (poster) p.set('poster', poster)
    if (pluginNameHint) p.set('pluginName', pluginNameHint)
    return `/extension/item?${p.toString()}`
  }, [detail, source, itemUrl, pluginNameHint, showTitle, typeHint, apiNameHint, poster])

  const playerServers: PlayerServer[] = useMemo(
    () =>
      allSources.map((s) => ({
        id: s.serverId,
        name: s.name,
        note: s.isCs3 ? 'CloudStream .cs3' : s.isStremio ? 'Stremio Addon' : s.kindLabel || 'Direct',
        tags: s.supportedCategories,
      })),
    [allSources],
  )

  const alternativeSources = useMemo(
    () => allSources.filter((s) => s.serverId !== source && !s.loadError),
    [allSources, source],
  )

  return (
    <main className="relative min-h-screen pb-14">
      <div className="mx-auto max-w-7xl lg:px-6 lg:pt-6">
        {/* Full-bleed Video Container */}
        <div className="relative aspect-video w-full overflow-hidden bg-black lg:shadow-2xl lg:shadow-black/40 lg:ring-1 lg:ring-white/10">
          {streams.length > 0 && activeStreamUrl && !linksError ? (
            <CinePlayer
              streamUrl={activeStreamUrl}
              fallbackStreamUrl={fallbackStreamUrl || undefined}
              title={showTitle}
              episode={activeEpisode?.episode ?? episodeParam}
              episodeTitle={activeEpisode?.name || undefined}
              totalEpisodes={filteredEpisodes.length || 1}
              availableEpisodes={filteredEpisodes.length || 1}
              animeId={detail?.tmdbIdHint || 0}
              isTmdb={Boolean(detail?.tmdbIdHint)}
              format={isSeries ? 'TV' : 'MOVIE'}
              streamFormat={activeStream?.format || null}
              fallbackImg={backdrop || null}
              directSubtitles={subtitles.map((s, idx) => ({
                id: s.id || `sub-${idx}`,
                label: s.label,
                lang: s.language,
                url: resolvePlayableExtensionUrl(s.url),
              }))}
              qualities={streams.map((s) => ({
                label: s.quality || 'Auto',
                url: resolvePlayableExtensionUrl(s.streamUrl),
                downloadUrl: resolvePlayableExtensionUrl(s.downloadUrl || s.streamUrl),
                downloadFileName: buildExtensionDownloadName(showTitle, activeEpisode, s.quality, s.format),
                rawUrl: s.streamUrl,
              }))}
              currentQuality={activeStream?.quality || 'Auto'}
              onQualityChange={(q: { label: string }) => {
                const idx = streams.findIndex((s) => (s.quality || 'Auto') === q.label)
                if (idx >= 0) setSelectedStreamIdx(idx)
              }}
              downloadUrl={resolvePlayableExtensionUrl(activeStream?.downloadUrl || activeStream?.streamUrl)}
              downloadFileName={buildExtensionDownloadName(
                showTitle,
                activeEpisode,
                activeStream?.quality || 'Auto',
                activeStream?.format || 'mp4',
              )}
              rawDownloadUrl={activeStream?.streamUrl}
              onDownload={handleTriggerDownload}
              servers={playerServers}
              serverId={detail?.serverId || source}
              onServer={(sid) => void handleSwitchExtensionServer(sid)}
              hasPrevEpisode={hasPrevEpisode}
              hasNextEpisode={hasNextEpisode}
              onPrevEpisode={() => {
                if (hasPrevEpisode) goToEpisode(filteredEpisodes[currentEpIndex - 1])
              }}
              onNextEpisode={() => {
                if (hasNextEpisode) goToEpisode(filteredEpisodes[currentEpIndex + 1])
              }}
              onSelectEpisode={(epNum: number) => {
                const target = filteredEpisodes.find((e) => e.episode === epNum)
                if (target) goToEpisode(target)
              }}
              switching={linksLoading || Boolean(switchingSourceId)}
              onSearchSource={() => setSearchOpen(true)}
              onStreamError={() => {
                if (selectedStreamIdx + 1 < streams.length) {
                  const nextIdx = selectedStreamIdx + 1
                  toast(`Switching to mirror (${streams[nextIdx].quality || 'Mirror'})`, 'info')
                  setSelectedStreamIdx(nextIdx)
                  return
                }
                const fmt = (activeStream?.format || '').toLowerCase()
                const urlLow = (activeStream?.streamUrl || '').toLowerCase()
                if (fmt === 'mkv' || urlLow.includes('.mkv')) {
                  setLinksError(
                    'Browser could not decode this MKV codec directly. Use Download below to play in VLC/MPV or switch to another extension.',
                  )
                } else {
                  setLinksError(
                    `Stream playback failed on ${activePluginName}. Retry extraction, Download, or switch extension below.`,
                  )
                }
              }}
            />
          ) : linksLoading || detailLoading ? (
            <div className="absolute inset-0 flex flex-col items-center justify-center gap-3 bg-black text-white/80">
              <Loader2 className="size-8 animate-spin text-accent" />
              <p className="text-sm font-medium">
                {detailLoading
                  ? `Loading details from ${activePluginName}…`
                  : `Extracting streams from ${activePluginName}…`}
              </p>
            </div>
          ) : (
            <div role="alert" className="absolute inset-0 flex flex-col items-center justify-center bg-black p-6 text-center text-white">
              <div className="flex max-w-lg flex-col items-center gap-3">
                <TriangleAlert className="size-8 text-amber-400" />
                <h2 className="font-display text-lg font-bold">
                  {linksError || detailError || `${activePluginName} found no playable streams`}
                </h2>
                <p className="text-xs text-white/65">
                  Some extension sites require interactive verification or may be temporarily offline. Retry extraction or switch to another installed extension below.
                </p>
                <div className="mt-2 flex flex-wrap items-center justify-center gap-2.5">
                  {activeStream && (
                    <button
                      type="button"
                      onClick={handleTriggerDownload}
                      className="inline-flex items-center gap-2 rounded-full bg-accent px-5 py-2 text-xs font-bold text-black transition hover:opacity-90 active:scale-95"
                    >
                      <Download className="size-3.5" />
                      Download ({activeStream.quality || 'Video'})
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => void runExtract(true)}
                    className="inline-flex items-center gap-2 rounded-full bg-white px-5 py-2 text-xs font-bold text-black transition hover:bg-white/90 active:scale-95"
                  >
                    <RefreshCw className="size-3.5" />
                    Retry Extraction
                  </button>
                  <button
                    type="button"
                    onClick={() => setSearchOpen(true)}
                    className="inline-flex items-center gap-2 rounded-full border border-accent/60 bg-accent/20 px-5 py-2 text-xs font-semibold text-white transition hover:bg-accent/35 active:scale-95"
                  >
                    <Search className="size-3.5" />
                    Wrong show? Search / Switch Server
                  </button>
                  <Link
                    to={`/browse?tab=extensions&q=${encodeURIComponent(showTitle)}`}
                    className="inline-flex items-center gap-2 rounded-full border border-white/20 bg-white/10 px-5 py-2 text-xs font-semibold text-white transition hover:bg-white/20"
                  >
                    <Search className="size-3.5" />
                    Search &ldquo;{showTitle}&rdquo; on All Extensions
                  </Link>
                </div>
                {alternativeSources.length > 0 && (
                  <div className="mt-3 flex flex-wrap items-center justify-center gap-1.5">
                    {alternativeSources.slice(0, 6).map((alt) => (
                      <button
                        key={alt.serverId}
                        type="button"
                        disabled={Boolean(switchingSourceId)}
                        onClick={() => void handleSwitchExtensionServer(alt.serverId)}
                        className="inline-flex items-center gap-1.5 rounded-full border border-white/15 bg-white/5 px-3 py-1 text-[11px] font-medium text-white/85 transition hover:border-white/35 hover:bg-white/15 disabled:opacity-50"
                      >
                        {switchingSourceId === alt.serverId && <Loader2 className="size-3 animate-spin" />}
                        Try {alt.name}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            </div>
          )}
        </div>

        {/* Title Bar + Controls */}
        <div className="mt-4 flex flex-wrap items-start justify-between gap-4 px-3 sm:px-6 lg:px-0">
          <div className="min-w-0">
            <Link
              to={detailsHref}
              className="mb-1 inline-flex items-center gap-1 text-xs font-semibold text-muted-foreground hover:text-primary"
            >
              <ChevronLeft className="size-3.5" /> Details
            </Link>
            <div className="flex flex-wrap items-center gap-2.5">
              <Link
                to={detailsHref}
                className="font-display text-2xl font-black tracking-tight text-foreground transition-colors hover:text-primary"
              >
                {showTitle}
              </Link>
              <span className="inline-flex items-center gap-1 rounded-full border border-primary/30 bg-primary/10 px-2.5 py-0.5 text-[11px] font-semibold text-primary">
                <Sparkles className="size-3" />
                {activePluginName}
              </span>
            </div>
            <p className="mt-1 text-sm text-muted-foreground">
              {isSeries && activeEpisode
                ? `Season ${activeEpisode.season || 1} · Episode ${activeEpisode.episode || 1}${
                    activeEpisode.name && activeEpisode.name.trim() !== String(activeEpisode.episode)
                      ? ` · ${activeEpisode.name.trim()}`
                      : ''
                  }`
                : [detail?.year, detail?.runtimeMinutes ? `${detail.runtimeMinutes} min` : null]
                    .filter(Boolean)
                    .join(' · ')}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => setSearchOpen((o) => !o)}
              className={cn(pill, 'inline-flex items-center gap-1.5 border-border bg-card/70 text-foreground hover:bg-card')}
            >
              <Search className="size-3.5" />
              Wrong show? Search / Switch
            </button>
            {activeStream && (
              <button
                type="button"
                onClick={handleTriggerDownload}
                className={cn(pill, 'inline-flex items-center gap-1.5 border-border bg-card/70 text-foreground hover:bg-card')}
              >
                <Download className="size-4" />
                Download ({activeStream.quality || 'Auto'})
              </button>
            )}
            {detail?.tmdbIdHint && (
              <Link
                to={`/movies/${detail.type === 'tv' ? 'tv' : 'movie'}/${detail.tmdbIdHint}`}
                className={cn(pill, 'inline-flex items-center gap-1.5 border-border bg-card/60 text-foreground hover:bg-card')}
              >
                Native Page <ExternalLink className="size-3.5" />
              </Link>
            )}
            {isSeries && filteredEpisodes.length > 0 && (
              <>
                <button
                  type="button"
                  disabled={!hasPrevEpisode}
                  onClick={() => hasPrevEpisode && goToEpisode(filteredEpisodes[currentEpIndex - 1])}
                  className={cn(pill, 'inline-flex items-center gap-1.5 border-border bg-card/60 text-foreground disabled:opacity-35')}
                >
                  <ChevronLeft className="size-4" /> Prev
                </button>
                <button
                  type="button"
                  disabled={!hasNextEpisode}
                  onClick={() => hasNextEpisode && goToEpisode(filteredEpisodes[currentEpIndex + 1])}
                  className={cn(pill, 'inline-flex items-center gap-1.5 border-transparent bg-foreground text-background disabled:opacity-35')}
                >
                  Next <ChevronRight className="size-4" />
                </button>
              </>
            )}
          </div>
        </div>

        {/* Wrong-Show / Extension Search & Server Switcher */}
        <div className="mt-4 px-3 sm:px-6 lg:mx-0 lg:px-0">
          <PlayerStreamTools
            title={showTitle}
            currentEpisode={activeEpisode?.episode ?? episodeParam}
            currentSeason={activeEpisode?.season ?? seasonParam}
            activeServerId={detail?.serverId || source}
            activeServerName={activePluginName}
            isExtensionServer={true}
            matchedItem={{
              title: showTitle,
              url: itemUrl,
              apiName: detail?.apiName || apiNameHint,
              episodeLabel: isSeries && activeEpisode ? `S${activeEpisode.season || 1} E${activeEpisode.episode || 1}` : undefined,
            }}
            onSelectDirectPick={(pick: PlayerDirectPick) => {
              const tmdbMatch = /^tmdb:\/\/(movie|tv)\/(\d+)/i.exec(pick.itemUrl)
              if (tmdbMatch) {
                const targetType = tmdbMatch[1].toLowerCase() === 'tv' ? 'tv' : 'movie'
                const targetId = tmdbMatch[2]
                const qs = new URLSearchParams()
                qs.set('p', pick.serverId)
                if (targetType === 'tv') {
                  qs.set('s', String(pick.season ?? seasonParam))
                  qs.set('e', String(pick.episode ?? episodeParam))
                }
                navigate(`/movies/watch/${targetType}/${targetId}?${qs.toString()}`)
                toast(`Switching to ${pick.title} on ${pick.serverId}`, 'success')
                return
              }
              lastExtractKeyRef.current = ''
              navigate(
                extensionWatchHref({
                  source: pick.serverId,
                  url: pick.itemUrl,
                  title: pick.title,
                  type: detail?.type || typeHint,
                  apiName: pick.apiName,
                  poster: posterHint || detail?.posterUrl || '',
                  s: pick.season ?? seasonParam,
                  e: pick.episode ?? episodeParam,
                  data: pick.epData,
                  dub: pick.dubStatus,
                }),
                { replace: true },
              )
              toast(`Switched to ${pick.title}`, 'success')
            }}
            searchOpen={searchOpen}
            onSearchOpenChange={setSearchOpen}
            disabled={linksLoading || Boolean(switchingSourceId)}
          />
        </div>

        {/* Extracted Quality / Mirror Links */}
        {streams.length > 0 && (
          <div className="mt-4 flex flex-wrap items-center gap-2 rounded-2xl border border-border/70 bg-card/50 px-4 py-3 mx-3 sm:mx-6 lg:mx-0">
            <span className="text-xs font-semibold text-muted-foreground">
              Extracted Links ({streams.length}):
            </span>
            {streams.map((st, idx) => (
              <button
                key={`${st.quality}-${idx}`}
                type="button"
                onClick={() => setSelectedStreamIdx(idx)}
                className={cn(
                  'rounded-full px-3.5 py-1 text-xs font-medium transition',
                  idx === selectedStreamIdx
                    ? 'bg-primary text-primary-foreground font-semibold'
                    : 'border border-border bg-background/60 text-muted-foreground hover:text-foreground',
                )}
              >
                {st.quality || `Link ${idx + 1}`}
                {st.format ? ` · ${st.format.toUpperCase()}` : ''}
              </button>
            ))}
          </div>
        )}

        {/* Extension Server Switcher */}
        {allSources.length > 1 && (
          <div className="mt-4 rounded-2xl border border-border/60 bg-card/40 px-4 py-3 mx-3 sm:mx-6 lg:mx-0">
            <div className="mb-2 flex items-center justify-between gap-2">
              <span className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                Extension Servers ({allSources.length})
              </span>
              <Link
                to={`/browse?tab=extensions&q=${encodeURIComponent(showTitle)}`}
                className="text-xs font-medium text-primary hover:underline"
              >
                Search all for &ldquo;{showTitle}&rdquo;
              </Link>
            </div>
            <div className="flex flex-wrap gap-1.5">
              {allSources.map((src) => {
                const active = src.serverId === source
                const busy = switchingSourceId === src.serverId
                return (
                  <button
                    key={src.serverId}
                    type="button"
                    disabled={Boolean(switchingSourceId)}
                    onClick={() => void handleSwitchExtensionServer(src.serverId)}
                    className={cn(
                      'inline-flex items-center gap-1.5 rounded-full px-3 py-1.5 text-xs font-medium transition',
                      active
                        ? 'bg-white text-black font-bold'
                        : 'border border-border bg-background/70 text-muted-foreground hover:border-foreground/40 hover:text-foreground disabled:opacity-50',
                    )}
                  >
                    {busy && <Loader2 className="size-3 animate-spin" />}
                    {src.name}
                    <span className="opacity-65 text-[10px]">{src.kindLabel}</span>
                  </button>
                )
              })}
            </div>
          </div>
        )}

        {/* Episodes Grid */}
        {detail && detail.episodes.length > 0 && (
          <div className="mt-8 px-3 sm:px-6 lg:px-0">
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
                        type="button"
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
                        type="button"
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
              {filteredEpisodes.map((ep, idx) => {
                const isPlaying =
                  activeEpisode?.data === ep.data &&
                  activeEpisode?.episode === ep.episode &&
                  activeEpisode?.season === ep.season
                return (
                  <button
                    key={`${ep.season}-${ep.episode}-${idx}`}
                    type="button"
                    onClick={() => goToEpisode(ep)}
                    className={cn(
                      'group flex items-center gap-3 rounded-xl border p-2.5 text-left transition',
                      isPlaying
                        ? 'border-primary bg-primary/10'
                        : 'border-border/70 bg-card/60 hover:border-border hover:bg-card',
                    )}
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
                )
              })}
            </div>
          </div>
        )}
      </div>
    </main>
  )
}

export default ExtensionWatchPage
