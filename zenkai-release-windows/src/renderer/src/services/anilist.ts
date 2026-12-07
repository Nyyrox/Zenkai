import type { AniAiringEntry, AniCardMedia, AniCharacterEdge, AniMedia, AniMediaDetails, AniRecommendationNode, AniStreamingEpisode, HomeData, WatchOrderEntry } from '../types/anime'
import { getSeason } from '../lib/utils'
import { fetchAnimeFallback } from './fallback'
import { AniListDownError, markAniListDown, markAniListUp } from '../lib/anilistStatus'
import { catalogFromMal, homeFromMal, searchFromMal } from './malFallback'
import { catalogFromKitsu, homeFromKitsu, searchFromKitsu } from './kitsuFallback'
import { getCustomShowById, searchCustomShows } from '../lib/customAnime'
import fallbackHomeData from '../data/fallback-home.json'

const ENDPOINT = 'https://graphql.anilist.co'
const TTL = 5 * 60 * 1000

const cache = new Map<string, { at: number; data: unknown }>()

async function gql<T>(query: string, variables: Record<string, unknown> = {}): Promise<T> {
  const key = query + JSON.stringify(variables)
  const hit = cache.get(key)
  if (hit && Date.now() - hit.at < TTL) return hit.data as T

  let res: Response
  try {
    res = await fetch(ENDPOINT, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify({ query, variables }),
    })
  } catch {
    throw new AniListDownError('AniList is unreachable right now.')
  }

  const json = await res.json().catch(() => null)

  if (!res.ok || json?.errors?.length) {
    if (res.status === 429 || res.status === 403) throw new AniListDownError(`AniList is unreachable or rate limited (${res.status}).`)
    if (res.status >= 500) throw new AniListDownError(`AniList is down (${res.status}).`)
    if (res.status === 404) throw new Error('Anime not found.')
    throw new Error(json?.errors?.[0]?.message ?? `AniList request failed (${res.status})`)
  }

  markAniListUp()
  cache.set(key, { at: Date.now(), data: json.data })
  return json.data as T
}

/** Pre-scraped authentic Zenkai web home dataset fallback */
function homeFromScraped(): Promise<HomeData> {
  const h = (fallbackHomeData as unknown as { home: HomeData })?.home
  if (h && h.trending?.length) {
    return Promise.resolve(h)
  }
  throw new Error('No scraped home data available.')
}

/** AniList first; when it is down try each fallback in order (Scraped, Kitsu, then MAL) and flag the site-wide banner. */
async function guard<T>(run: () => Promise<T>, ...fbs: (() => Promise<T>)[]): Promise<T> {
  try {
    return await run()
  } catch (err) {
    markAniListDown()
    for (const fb of fbs) {
      try {
        return await fb()
      } catch {
        /* next fallback */
      }
    }
    if (err instanceof AniListDownError) {
      throw new Error('AniList is down and every fallback failed too. Try again in a minute.')
    }
    throw err
  }
}

const MEDIA_FIELDS = /* GraphQL */ `
  fragment MediaFields on Media {
    id
    idMal
    title { romaji english native }
    coverImage { extraLarge large color }
    bannerImage
    season
    bannerImage
    description(asHtml: false)
    genres
    averageScore
    popularity
    episodes
    duration
    format
    status
    season
    seasonYear
    trailer { id site thumbnail }
    nextAiringEpisode { episode airingAt timeUntilAiring }
  }
`

const CARD_FIELDS = /* GraphQL */ `
  fragment CardFields on Media {
    id
    idMal
    title { romaji english native }
    coverImage { extraLarge large color }
    bannerImage
    season
    genres
    averageScore
    episodes
    format
    status
    seasonYear
  }
`

/* ---------- Home: one request, five rows (only the hero rows carry full fields) ---------- */
export const fetchHome = (): Promise<HomeData> => guard(homeAniList, homeFromScraped, homeFromKitsu, homeFromMal)
async function homeAniList(): Promise<HomeData> {
  const { season, year } = getSeason()
  const query = /* GraphQL */ `
    query ($season: MediaSeason, $year: Int) {
      trending: Page(perPage: 20) {
        media(type: ANIME, sort: TRENDING_DESC, isAdult: false) { ...MediaFields }
      }
      season: Page(perPage: 18) {
        media(type: ANIME, season: $season, seasonYear: $year, sort: POPULARITY_DESC, isAdult: false) { ...CardFields }
      }
      popular: Page(perPage: 18) {
        media(type: ANIME, sort: POPULARITY_DESC, isAdult: false) { ...CardFields }
      }
      top: Page(perPage: 18) {
        media(type: ANIME, sort: SCORE_DESC, isAdult: false) { ...CardFields }
      }
      upcoming: Page(perPage: 18) {
        media(type: ANIME, status: NOT_YET_RELEASED, sort: POPULARITY_DESC, isAdult: false) { ...CardFields }
      }
    }
    ${MEDIA_FIELDS}
    ${CARD_FIELDS}
  `
  type P<T> = { media: T[] }
  const data = await gql<{ trending: P<AniMedia>; season: P<AniCardMedia>; popular: P<AniCardMedia>; top: P<AniCardMedia>; upcoming: P<AniCardMedia> }>(
    query,
    { season, year },
  )
  return {
    trending: data.trending.media,
    season: data.season.media,
    popular: data.popular.media,
    top: data.top.media,
    upcoming: data.upcoming.media,
  }
}

/* ---------- Search ---------- */
export const searchAnime = async (search: string, genre?: string): Promise<AniMedia[]> => {
  const custom = searchCustomShows(search)
  let results: AniMedia[] = []
  try {
    results = await guard(() => searchAniList(search, genre), () => searchFromKitsu(search), () => searchFromMal(search))
  } catch {
    results = []
  }
  if (custom.length) {
    const existing = new Set(results.map((r) => r.id))
    const fresh = custom.filter((c) => !existing.has(c.id))
    return [...fresh, ...results]
  }
  return results
}
async function searchAniList(search: string, genre?: string): Promise<AniMedia[]> {
  const query = /* GraphQL */ `
    query ($search: String, $genre: String, $sort: [MediaSort]) {
      Page(perPage: 12) {
        media(type: ANIME, search: $search, genre: $genre, sort: $sort, isAdult: false) { ...MediaFields }
      }
    }
    ${MEDIA_FIELDS}
  `
  const variables: Record<string, unknown> = {
    sort: search ? ['SEARCH_MATCH', 'POPULARITY_DESC'] : ['POPULARITY_DESC'],
  }
  if (search) variables.search = search
  if (genre) variables.genre = genre
  const data = await gql<{ Page: { media: AniMedia[] } }>(query, variables)
  return data.Page.media
}

/* ---------- Details ---------- */
export type VoiceLanguage = 'JAPANESE' | 'ENGLISH'

const DETAILS_QUERY = /* GraphQL */ `
  query ($id: Int, $idMal: Int, $voiceLang: StaffLanguage = JAPANESE) {
    Media(id: $id, idMal: $idMal, type: ANIME) {
      ...MediaFields
      meanScore
      favourites
      source
      countryOfOrigin
      siteUrl
      startDate { year month day }
      endDate { year month day }
      synonyms
      studios { edges { isMain node { id name } } }
      tags { name rank isMediaSpoiler }
      rankings { rank type allTime year season context }
      characters(sort: [ROLE, RELEVANCE], perPage: 12) {
        edges {
          role
          node { id name { full } image { large } }
          voiceActors(language: $voiceLang, sort: RELEVANCE) { id name { full } image { large } }
        }
      }
      staff(sort: RELEVANCE, perPage: 8) {
        edges { role node { id name { full } image { large } } }
      }
      relations {
        edges {
          relationType(version: 2)
          node {
            id type
            title { romaji english native }
            coverImage { large color }
            format status averageScore seasonYear episodes
          }
        }
      }
      recommendations(sort: RATING_DESC, perPage: 14) {
        nodes {
          mediaRecommendation {
            id
            title { romaji english native }
            coverImage { large color }
            averageScore format episodes seasonYear
          }
        }
      }
      externalLinks { site url }
      streamingEpisodes { title thumbnail }
      stats {
        scoreDistribution { score amount }
        statusDistribution { status amount }
      }
    }
  }
  ${MEDIA_FIELDS}
`

/** AniList first; if it's down / rate limited, rebuild the page from TMDB (ids via AniBridge). "Not found" is not a fallback case. */
async function withFallback(run: () => Promise<AniMediaDetails>, id: number, fromMal: boolean): Promise<AniMediaDetails> {
  try {
    return await run()
  } catch (err) {
    if (err instanceof Error && err.message === 'Anime not found.') throw err
    markAniListDown()
    // Check pre-scraped authentic dataset first
    const cached = (fallbackHomeData as unknown as { details?: Record<string, AniMediaDetails> })?.details?.[String(id)]
    if (!fromMal && cached) {
      return cached
    }
    try {
      return await fetchAnimeFallback(id, fromMal)
    } catch {
      throw err
    }
  }
}

export const fetchAnimeById = (id: number, voiceLang: VoiceLanguage = 'JAPANESE') => {
  const custom = getCustomShowById(id)
  if (custom) return Promise.resolve(custom)
  return withFallback(async () => (await gql<{ Media: AniMediaDetails }>(DETAILS_QUERY, { id, voiceLang })).Media, id, false)
}

export const fetchAnimeByMalId = (idMal: number, voiceLang: VoiceLanguage = 'JAPANESE') =>
  withFallback(async () => (await gql<{ Media: AniMediaDetails }>(DETAILS_QUERY, { idMal, voiceLang })).Media, idMal, true)

const CHARACTERS_QUERY = /* GraphQL */ `
  query ($id: Int, $voiceLang: StaffLanguage = JAPANESE) {
    Media(id: $id, type: ANIME) {
      characters(sort: [ROLE, RELEVANCE], perPage: 12) {
        edges {
          role
          node { id name { full } image { large } }
          voiceActors(language: $voiceLang, sort: RELEVANCE) { id name { full } image { large } }
        }
      }
    }
  }
`

export async function fetchAnimeCharacters(id: number, voiceLang: VoiceLanguage = 'JAPANESE'): Promise<AniCharacterEdge[]> {
  const custom = getCustomShowById(id)
  if (custom) return custom.characters?.edges ?? []
  const data = await gql<{ Media: { characters: { edges: AniCharacterEdge[] } } | null }>(CHARACTERS_QUERY, { id, voiceLang })
  return data.Media?.characters?.edges ?? []
}

/* ---------- Catalog (Trending / Popular / Top / Browse) ---------- */
export interface CatalogParams {
  search?: string
  genre?: string
  format?: string
  year?: number
  season?: string
  status?: string
  sort: string
  minPopularity?: number
}

export const fetchCatalog = async (p: CatalogParams, page: number): Promise<{ items: AniCardMedia[]; hasNext: boolean }> => {
  const custom = page === 1 && p.search ? (searchCustomShows(p.search) as unknown as AniCardMedia[]) : []
  const res = await guard(
    () => catalogAniList(p, page),
    () => catalogFromKitsu(p, page),
    () => catalogFromMal(p, page),
  )
  if (custom.length) {
    const existing = new Set(res.items.map((i) => i.id))
    const fresh = custom.filter((c) => !existing.has(c.id))
    return {
      items: [...fresh, ...res.items],
      hasNext: res.hasNext,
    }
  }
  return res
}
async function catalogAniList(p: CatalogParams, page: number): Promise<{ items: AniCardMedia[]; hasNext: boolean }> {
  const query = /* GraphQL */ `
    query ($page: Int, $search: String, $genre: String, $format: MediaFormat, $year: Int, $season: MediaSeason, $status: MediaStatus, $sort: [MediaSort], $pop: Int) {
      Page(page: $page, perPage: 24) {
        pageInfo { hasNextPage }
        media(type: ANIME, isAdult: false, search: $search, genre: $genre, format: $format, seasonYear: $year, season: $season, status: $status, sort: $sort, popularity_greater: $pop) { ...CardFields }
      }
    }
    ${CARD_FIELDS}
  `
  const variables: Record<string, unknown> = { page, sort: [p.sort] }
  if (p.search) {
    variables.search = p.search
    variables.sort = ['SEARCH_MATCH', p.sort]
  }
  if (p.genre) variables.genre = p.genre
  if (p.format) variables.format = p.format
  if (p.year) variables.year = p.year
  if (p.season) variables.season = p.season
  if (p.status) variables.status = p.status
  if (p.minPopularity) variables.pop = p.minPopularity
  const data = await gql<{ Page: { pageInfo: { hasNextPage: boolean }; media: AniCardMedia[] } }>(query, variables)
  return { items: data.Page.media, hasNext: data.Page.pageInfo.hasNextPage }
}

/* ---------- Schedule ---------- */
export const fetchAiring = (from: number, to: number): Promise<AniAiringEntry[]> =>
  airingAniList(from, to).catch((err) => {
    if (!(err instanceof AniListDownError)) throw err
    markAniListDown()
    throw new Error('AniList is down, and the schedule needs it. Try again in a minute.')
  })
async function airingAniList(from: number, to: number): Promise<AniAiringEntry[]> {
  const query = /* GraphQL */ `
    query ($page: Int, $from: Int, $to: Int) {
      Page(page: $page, perPage: 50) {
        pageInfo { hasNextPage }
        airingSchedules(airingAt_greater: $from, airingAt_lesser: $to, sort: TIME) {
          id airingAt episode
          media {
            id idMal title { romaji english native } coverImage { extraLarge large color }
    bannerImage
    season
            genres averageScore episodes format status seasonYear isAdult countryOfOrigin popularity
          }
        }
      }
    }
  `
  type Res = { Page: { pageInfo: { hasNextPage: boolean }; airingSchedules: AniAiringEntry[] } }
  const out: AniAiringEntry[] = []
  for (let page = 1; page <= 4; page++) {
    const data = await gql<Res>(query, { page, from, to })
    out.push(...data.Page.airingSchedules)
    if (!data.Page.pageInfo.hasNextPage) break
  }
  return out.filter((e) => !e.media.isAdult)
}

/* ---------- Light details for the player page ---------- */
const LITE_QUERY = /* GraphQL */ `
  query ($id: Int) {
    Media(id: $id, type: ANIME) {
      ...MediaFields
      streamingEpisodes { title thumbnail }
      relations {
        edges {
          relationType(version: 2)
          node { id type format title { romaji english native } }
        }
      }
    }
  }
  ${MEDIA_FIELDS}
`
export interface AniLite extends AniMedia {
  streamingEpisodes: AniStreamingEpisode[]
  relations: { edges: { relationType: string; node: { id: number; type: string; format: string | null; title: AniMedia['title'] } }[] }
}

export const fetchAnimeLite = (id: number): Promise<AniLite> => {
  const custom = getCustomShowById(id)
  if (custom) return Promise.resolve(custom as unknown as AniLite)
  return guard(
    async () => (await gql<{ Media: AniLite }>(LITE_QUERY, { id })).Media,
    () => fetchAnimeFallback(id, false) as Promise<AniLite>,
  )
}

/** "More like this": AniList's community recommendations, best rated first. Never throws, an empty list just hides the row. */
export async function fetchRecommendations(id: number): Promise<AniRecommendationNode[]> {
  if (getCustomShowById(id)) return []
  const query = /* GraphQL */ `
    query ($id: Int) {
      Media(id: $id, type: ANIME) {
        recommendations(sort: RATING_DESC, perPage: 14) {
          nodes {
            mediaRecommendation {
              id
              title { romaji english native }
              coverImage { large color }
              averageScore format episodes seasonYear
            }
          }
        }
      }
    }
  `
  try {
    return (await gql<{ Media: { recommendations: { nodes: AniRecommendationNode[] } } }>(query, { id })).Media.recommendations.nodes
  } catch {
    return []
  }
}

/* ---------- Watch order (franchise walk through PREQUEL / SEQUEL / SIDE_STORY / SPIN_OFF / PARENT) ---------- */
interface OrderNode {
  id: number
  type: string
  title: AniMedia['title']
  format: string | null
  status: string | null
  episodes: number | null
  seasonYear: number | null
  averageScore: number | null
  startDate: { year: number | null; month: number | null; day: number | null }
  coverImage: { large: string | null; color: string | null }
  relations: { edges: { relationType: string; node: { id: number; type: string } }[] }
}

const FOLLOW = new Set(['PREQUEL', 'SEQUEL', 'PARENT', 'SIDE_STORY', 'SPIN_OFF'])
const EXTRA_FORMATS = new Set(['SPECIAL', 'OVA', 'MUSIC', 'TV_SHORT'])

export async function fetchWatchOrder(rootId: number): Promise<WatchOrderEntry[]> {
  const query = /* GraphQL */ `
    query ($ids: [Int]) {
      Page(perPage: 50) {
        media(id_in: $ids, type: ANIME) {
          id type title { romaji english native } format status episodes seasonYear averageScore
          startDate { year month day } coverImage { large color }
          relations { edges { relationType(version: 2) node { id type } } }
        }
      }
    }
  `
  const nodes = new Map<number, OrderNode>()
  const meta = new Map<number, { side: boolean; relation: string }>([[rootId, { side: false, relation: 'This anime' }]])
  let frontier = [rootId]

  for (let depth = 0; depth < 7 && frontier.length && nodes.size < 40; depth++) {
    const data = await gql<{ Page: { media: OrderNode[] } }>(query, { ids: frontier })
    const next: number[] = []
    for (const n of data.Page.media) {
      nodes.set(n.id, n)
      const here = meta.get(n.id)!
      for (const e of n.relations.edges) {
        if (!FOLLOW.has(e.relationType) || e.node.type !== 'ANIME' || meta.has(e.node.id)) continue
        const side = here.side || e.relationType === 'SIDE_STORY' || e.relationType === 'SPIN_OFF'
        meta.set(e.node.id, { side, relation: e.relationType })
        next.push(e.node.id)
      }
    }
    frontier = next
  }

  const stamp = (n: OrderNode) => (n.startDate.year ?? n.seasonYear ?? 9999) * 10000 + (n.startDate.month ?? 12) * 100 + (n.startDate.day ?? 28)
  return [...nodes.values()]
    .sort((a, b) => stamp(a) - stamp(b))
    .map((n) => {
      const m = meta.get(n.id)!
      return {
        id: n.id,
        title: n.title,
        image: n.coverImage.large,
        color: n.coverImage.color,
        format: n.format,
        status: n.status,
        episodes: n.episodes,
        year: n.startDate.year ?? n.seasonYear,
        score: n.averageScore,
        main: !m.side && !EXTRA_FORMATS.has(n.format ?? ''),
        relation: m.relation,
      }
    })
}

export interface LatestEpisodeItem {
  id: number
  airingAt: number
  episode: number
  media: {
    id: number
    title: { romaji?: string | null; english?: string | null; native?: string | null }
    coverImage: { extraLarge?: string | null; large?: string | null; color?: string | null }
    bannerImage?: string | null
    format?: string | null
    genres?: string[] | null
    season?: string | null
    seasonYear?: number | null
    averageScore?: number | null
  }
}

export async function fetchLatestEpisodes(perPage = 20): Promise<LatestEpisodeItem[]> {
  const query = /* GraphQL */ `
    query ($perPage: Int) {
      Page(page: 1, perPage: $perPage) {
        airingSchedules(notYetAired: false, sort: TIME_DESC) {
          id
          airingAt
          episode
          media {
            id
            title { english romaji native }
            coverImage { extraLarge large color }
            bannerImage
            format
            genres
            season
            seasonYear
            averageScore
          }
        }
      }
    }
  `
  try {
    const res = await gql<{ Page: { airingSchedules: LatestEpisodeItem[] } }>(query, { perPage })
    return res.Page.airingSchedules || []
  } catch {
    const scraped = (fallbackHomeData as unknown as { latestEpisodes?: LatestEpisodeItem[] })?.latestEpisodes
    if (scraped?.length) {
      return scraped.slice(0, perPage)
    }
    return []
  }
}
