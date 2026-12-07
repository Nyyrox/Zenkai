import { lazy, Suspense, useEffect, useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { Compass, Puzzle, Search } from 'lucide-react'
import { AnimeRow } from '../components/AnimeRow'
import { BookRow } from '../components/BookRow'
import { ContinueReading } from '../components/ContinueReading'
import { ContinueRow } from '../components/ContinueRow'
import { ErrorState } from '../components/ErrorState'
import { GenreMarquee } from '../components/GenreMarquee'
import { HeroCarousel } from '../components/HeroCarousel'
import { HeroLoader } from '../components/HeroLoader'
import { LatestEpisodesRow } from '../components/LatestEpisodesRow'
import { MovieHero } from '../components/MovieHero'
import { PageLoader } from '../components/PageLoader'
import { useSearch } from '../context/SearchContext'
import { useAsync } from '../hooks/useAsync'
import { mediaToCard } from '../lib/mappers'
import { toMovieCard } from '../lib/movieCards'
import { cn, getSeason, humanize } from '../lib/utils'
import { fetchHome, fetchLatestEpisodes } from '../services/anilist'
import { fetchMalTop } from '../services/jikan'
import { malToCard } from '../lib/mappers'
import { fetchShelf } from '../services/movies'

const MangaHomePage = lazy(() => import('./MangaHomePage'))
const NovelHomePage = lazy(() => import('./NovelHomePage'))

export type UnifiedHomeCategory = 'all' | 'anime' | 'movies' | 'series' | 'manga' | 'novel'

const CATEGORIES: { id: UnifiedHomeCategory; label: string }[] = [
  { id: 'all', label: 'All' },
  { id: 'anime', label: 'Anime' },
  { id: 'movies', label: 'Movies' },
  { id: 'series', label: 'Series' },
  { id: 'manga', label: 'Manga' },
  { id: 'novel', label: 'Novels' },
]

const fetchMal = () => fetchMalTop(18).catch(() => null)

function normalizeCategory(raw?: string | null): UnifiedHomeCategory {
  switch ((raw ?? '').toLowerCase()) {
    case 'anime':
      return 'anime'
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
    default:
      return 'all'
  }
}

export default function UnifiedHomePage({
  initialCategory = 'all',
}: {
  initialCategory?: UnifiedHomeCategory
}) {
  const [params, setParams] = useSearchParams()
  const { openSearch } = useSearch()
  const urlCat = params.get('cat')
  const [category, setCategory] = useState<UnifiedHomeCategory>(
    urlCat ? normalizeCategory(urlCat) : initialCategory,
  )

  useEffect(() => {
    if (urlCat) {
      setCategory(normalizeCategory(urlCat))
    } else if (initialCategory !== 'all') {
      setCategory(initialCategory)
    }
  }, [urlCat, initialCategory])

  const selectCategory = (next: UnifiedHomeCategory) => {
    setCategory(next)
    const updated = new URLSearchParams(params)
    if (next === 'all') updated.delete('cat')
    else updated.set('cat', next)
    setParams(updated, { replace: true })
  }

  useEffect(() => {
    const label = CATEGORIES.find((c) => c.id === category)?.label ?? 'Home'
    document.title = category === 'all' ? 'Zenkai — Watch & Read' : `${label} — Zenkai`
  }, [category])

  const needsMovies = category === 'all' || category === 'movies' || category === 'series'
  const needsAnime = category === 'all' || category === 'anime'

  const animeHome = useAsync(
    () => (needsAnime ? fetchHome() : Promise.resolve(null)),
    [needsAnime],
  )
  const latestEpisodes = useAsync(
    () => (needsAnime ? fetchLatestEpisodes().catch(() => []) : Promise.resolve([])),
    [needsAnime],
  )
  const malTop = useAsync(
    () => (category === 'anime' ? fetchMal() : Promise.resolve(null)),
    [category],
  )

  const mediaData = useAsync(async () => {
    if (!needsMovies) return null
    const [trendMovie, popMovie, nowMovie, topMovie, trendTv, popTv, topTv] = await Promise.all([
      fetchShelf('movie', 'trending').catch(() => null),
      fetchShelf('movie', 'popular').catch(() => null),
      fetchShelf('movie', 'now_playing').catch(() => null),
      fetchShelf('movie', 'top_rated').catch(() => null),
      fetchShelf('tv', 'trending').catch(() => null),
      fetchShelf('tv', 'popular').catch(() => null),
      fetchShelf('tv', 'top_rated').catch(() => null),
    ])
    return {
      trendMovie: trendMovie?.items ?? [],
      popMovie: popMovie?.items ?? [],
      nowMovie: nowMovie?.items ?? [],
      topMovie: topMovie?.items ?? [],
      trendTv: trendTv?.items ?? [],
      popTv: popTv?.items ?? [],
      topTv: topTv?.items ?? [],
    }
  }, [needsMovies])

  const { season, year } = getSeason()

  const animeHeroItems = useMemo(() => {
    const list = animeHome.data?.trending ?? []
    const withBanner = list.filter((m) => m.bannerImage)
    return (withBanner.length >= 6 ? withBanner : list).slice(0, 12)
  }, [animeHome.data])

  const movieHeroItems = useMemo(() => {
    if (!mediaData.data) return []
    const pool =
      category === 'series'
        ? [...mediaData.data.trendTv, ...mediaData.data.popTv]
        : category === 'movies'
          ? [...mediaData.data.trendMovie, ...mediaData.data.popMovie]
          : [...mediaData.data.trendMovie, ...mediaData.data.trendTv, ...mediaData.data.popMovie]
    const seen = new Set<string>()
    return pool
      .filter((it) => it.backdrop && !seen.has(`${it.type}:${it.id}`) && seen.add(`${it.type}:${it.id}`))
      .slice(0, 8)
  }, [mediaData.data, category])

  const animeRows = useMemo(
    () => ({
      trending: animeHome.data?.trending.map(mediaToCard),
      season: animeHome.data?.season.map(mediaToCard),
      popular: animeHome.data?.popular.map(mediaToCard),
      top: animeHome.data?.top.map(mediaToCard),
      upcoming: animeHome.data?.upcoming.map(mediaToCard),
      mal: malTop.data?.map(malToCard),
    }),
    [animeHome.data, malTop.data],
  )

  const browseShortcut =
    category === 'anime'
      ? '/browse?tab=anime'
      : category === 'movies'
        ? '/browse?tab=movies'
        : category === 'series'
          ? '/browse?tab=series'
          : category === 'manga'
            ? '/browse?tab=manga'
            : category === 'novel'
              ? '/browse?tab=novel'
              : '/browse'

  return (
    <main className="min-h-screen w-full">
      {/* APK-style Sticky Unified Category Bar */}
      <div className="sticky top-14 md:top-14 z-30 border-b border-border/40 bg-background/85 backdrop-blur-xl">
        <div className="mx-auto flex max-w-7xl items-center gap-3 px-4 py-2.5 sm:px-6">
          <div
            role="tablist"
            aria-label="Home categories"
            className="no-scrollbar flex flex-1 items-center gap-1.5 overflow-x-auto"
          >
            {CATEGORIES.map((c) => {
              const active = category === c.id
              return (
                <button
                  key={c.id}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => selectCategory(c.id)}
                  className={cn(
                    'shrink-0 rounded-full px-4 py-1.5 text-xs font-semibold transition-all active:scale-95',
                    active
                      ? 'bg-foreground text-background shadow-sm'
                      : 'border border-border/60 bg-card/60 text-muted hover:text-foreground',
                  )}
                >
                  {c.label}
                </button>
              )
            })}
          </div>

          <div className="flex shrink-0 items-center gap-1.5">
            <button
              type="button"
              onClick={() => openSearch()}
              className="inline-flex items-center gap-1.5 rounded-full border border-border/70 bg-card/80 px-3 py-1.5 text-xs font-medium text-muted transition hover:border-accent/50 hover:text-foreground"
            >
              <Search className="size-3.5" />
              <span className="hidden sm:inline">Search</span>
            </button>
            <Link
              to={browseShortcut}
              className="inline-flex items-center gap-1.5 rounded-full bg-accent px-3 py-1.5 text-xs font-semibold text-accent-fg transition hover:brightness-110"
            >
              <Compass className="size-3.5" />
              <span className="hidden sm:inline">Browse</span>
            </Link>
            <Link
              to="/browse?tab=extensions"
              title="Browse & Search Extensions"
              className="hidden sm:inline-flex items-center gap-1.5 rounded-full border border-border/70 bg-card/80 px-3 py-1.5 text-xs font-medium text-muted transition hover:border-accent/50 hover:text-foreground"
            >
              <Puzzle className="size-3.5 text-accent" />
              <span>Extensions</span>
            </Link>
          </div>
        </div>
      </div>

      {/* Category Feed */}
      {category === 'manga' ? (
        <Suspense fallback={<PageLoader />}>
          <MangaHomePage />
        </Suspense>
      ) : category === 'novel' ? (
        <Suspense fallback={<PageLoader />}>
          <NovelHomePage />
        </Suspense>
      ) : category === 'anime' ? (
        <>
          {animeHome.loading ? (
            <div className="relative h-[74svh] min-h-[480px] max-h-[720px] overflow-hidden">
              <HeroLoader />
            </div>
          ) : animeHome.error ? (
            <div className="grid min-h-[55svh] place-items-center px-4 pt-12">
              <ErrorState message={animeHome.error.message} onRetry={animeHome.reload} />
            </div>
          ) : (
            <HeroCarousel items={animeHeroItems} />
          )}

          <div className="relative z-20 mt-4 space-y-10 md:space-y-14 pb-24">
            <ContinueRow />
            <LatestEpisodesRow
              items={latestEpisodes.data ?? []}
              loading={latestEpisodes.loading}
            />
            <GenreMarquee />
            <AnimeRow
              id="trending"
              viewAll="/browse?tab=anime&sort=TRENDING_DESC"
              eyebrow="Right now"
              title="Trending Anime"
              items={animeRows.trending}
              loading={animeHome.loading}
              error={animeHome.error?.message}
              onRetry={animeHome.reload}
            />
            <AnimeRow
              id="season"
              viewAll={`/browse?tab=anime&season=${season}&year=${year}`}
              eyebrow={`${humanize(season)} ${year}`}
              title="Airing This Season"
              items={animeRows.season}
              loading={animeHome.loading}
              error={animeHome.error?.message}
              onRetry={animeHome.reload}
            />
            <AnimeRow
              id="popular"
              viewAll="/browse?tab=anime"
              eyebrow="Fan favourites"
              title="All-Time Popular"
              items={animeRows.popular}
              loading={animeHome.loading}
              error={animeHome.error?.message}
              onRetry={animeHome.reload}
            />
            <AnimeRow
              id="top"
              viewAll="/browse?tab=anime&sort=SCORE_DESC"
              eyebrow="Highest rated"
              title="Top Rated Anime"
              items={animeRows.top}
              loading={animeHome.loading}
              error={animeHome.error?.message}
              onRetry={animeHome.reload}
            />
          </div>
        </>
      ) : (
        /* Unified 'All' / 'Movies' / 'Series' Feed (matching APK UnifiedHomeScreen.kt) */
        <>
          <MovieHero items={movieHeroItems} loading={mediaData.loading} />

          <div className="relative z-20 mt-6 space-y-12 sm:space-y-14 pb-28">
            <ContinueRow />
            {category === 'all' && <ContinueReading kind="manga" />}

            {(category === 'all' || category === 'movies') && (
              <>
                <BookRow
                  eyebrow="Trending Movies"
                  title="Trending Movies"
                  items={mediaData.data?.trendMovie.map(toMovieCard)}
                  loading={mediaData.loading}
                  ranked
                />
                <BookRow
                  eyebrow="Popular"
                  title="Popular Movies"
                  items={mediaData.data?.popMovie.map(toMovieCard)}
                  loading={mediaData.loading}
                />
              </>
            )}

            {(category === 'all' || category === 'series') && (
              <>
                <BookRow
                  eyebrow="This week"
                  title="Trending Series"
                  items={mediaData.data?.trendTv.map(toMovieCard)}
                  loading={mediaData.loading}
                  ranked
                />
                <BookRow
                  eyebrow="Binge"
                  title="Popular Series"
                  items={mediaData.data?.popTv.map(toMovieCard)}
                  loading={mediaData.loading}
                />
              </>
            )}

            {category === 'all' && (
              <>
                <AnimeRow
                  id="all_anime_trending"
                  viewAll="/browse?tab=anime&sort=TRENDING_DESC"
                  eyebrow="Right now"
                  title="Trending Anime"
                  items={animeRows.trending}
                  loading={animeHome.loading}
                />
                <LatestEpisodesRow
                  items={latestEpisodes.data ?? []}
                  loading={latestEpisodes.loading}
                />
                <AnimeRow
                  id="all_anime_popular"
                  viewAll="/browse?tab=anime"
                  eyebrow="Fan favourites"
                  title="Popular Anime"
                  items={animeRows.popular}
                  loading={animeHome.loading}
                />
                <AnimeRow
                  id="all_anime_top"
                  viewAll="/browse?tab=anime&sort=SCORE_DESC"
                  eyebrow="Critically acclaimed"
                  title="Top Rated Anime"
                  items={animeRows.top}
                  loading={animeHome.loading}
                />
              </>
            )}

            {category === 'movies' && (
              <>
                <BookRow
                  eyebrow="In theaters"
                  title="Now Playing"
                  items={mediaData.data?.nowMovie.map(toMovieCard)}
                  loading={mediaData.loading}
                />
                <BookRow
                  eyebrow="All time"
                  title="Top Rated Movies"
                  items={mediaData.data?.topMovie.map(toMovieCard)}
                  loading={mediaData.loading}
                />
              </>
            )}

            {category === 'series' && (
              <BookRow
                eyebrow="Critics love"
                title="Top Rated Series"
                items={mediaData.data?.topTv.map(toMovieCard)}
                loading={mediaData.loading}
              />
            )}
          </div>
        </>
      )}
    </main>
  )
}
