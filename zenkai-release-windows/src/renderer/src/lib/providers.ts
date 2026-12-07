// Embed provider registry + URL builder. Runs in the browser: zero Worker requests.
type SearchType  = 'tmdb' | 'anilist';
type ContentType = 'movie' | 'tv' | 'anime';

type Tag = 'Multi audio' | '4K' | 'Direct' | 'Regional';

interface ProviderDef {
  id:             string;
  label:          string;
  searchType:     SearchType;
  contentTypes:   ContentType[];
  priority:       number;
  /** badges shown next to the server name */
  tags?: Tag[];
  movieUrl?:      (id: number | string, lang?: string) => string;
  tvUrl?:         (id: number | string, s: number, e: number, lang?: string) => string;
  animeUrl?:      (id: number | string, ep: number, lang?: string) => string;
}

// Embed hosts that stopped serving content (re-checked 2026-11-18). They only produce a dead
// player frame, so they are hidden from the movie/TV server list instead of being offered.
const UNREACHABLE = new Set([
  'cinemaos', // connection aborted
  'videasy', // TLS certificate failure
  'vidup', // upstream 500
  'vidcore', // upstream 500
  'vidsrc-ru', // domain parked
  'vidlove', // DNS no longer resolves
  '1embed', // connection timeout
]);

const PROVIDER_DEFS: ProviderDef[] = [
  // ── Direct APK-style Movie & TV Servers (no third-party iframe embeds or regional duplicate) ──
  {
    id: 'moviebox', label: 'MovieBox',
    searchType: 'tmdb', contentTypes: ['movie', 'tv'], priority: 0,
    tags: ['Direct', 'Multi audio'],
    movieUrl: (id) => `/api/movies/stream?id=${id}&type=movie`,
    tvUrl:    (id, s, e) => `/api/movies/stream?id=${id}&type=tv&s=${s}&e=${e}`,
  },
  {
    id: 'hdhub4u', label: 'HDHub4u',
    searchType: 'tmdb', contentTypes: ['movie', 'tv'], priority: 1,
    tags: ['Direct', '4K'],
    movieUrl: (id) => `/api/movies/stream?id=${id}&type=movie&server=hdhub4u`,
    tvUrl:    (id, s, e) => `/api/movies/stream?id=${id}&type=tv&s=${s}&e=${e}&server=hdhub4u`,
  },
  {
    id: 'moviesdrive', label: 'MoviesDrive',
    searchType: 'tmdb', contentTypes: ['movie', 'tv'], priority: 2,
    tags: ['Direct', '4K'],
    movieUrl: (id) => `/api/movies/stream?id=${id}&type=movie&server=moviesdrive`,
    tvUrl:    (id, s, e) => `/api/movies/stream?id=${id}&type=tv&s=${s}&e=${e}&server=moviesdrive`,
  },
  {
    id: 'bollyflix', label: 'Bollyflix',
    searchType: 'tmdb', contentTypes: ['movie', 'tv'], priority: 3,
    tags: ['Direct', 'Regional'],
    movieUrl: (id) => `/api/movies/stream?id=${id}&type=movie&server=bollyflix`,
    tvUrl:    (id, s, e) => `/api/movies/stream?id=${id}&type=tv&s=${s}&e=${e}&server=bollyflix`,
  },
  {
    id: 'rogmovies', label: 'RogMovies',
    searchType: 'tmdb', contentTypes: ['movie', 'tv'], priority: 4,
    tags: ['Direct', 'Regional'],
    movieUrl: (id) => `/api/movies/stream?id=${id}&type=movie&server=rogmovies`,
    tvUrl:    (id, s, e) => `/api/movies/stream?id=${id}&type=tv&s=${s}&e=${e}&server=rogmovies`,
  },
  // ── Anime Providers (untouched for Anime playback) ─────────────────────────
  {
    id: 'videasy-anime', label: 'Iron Man Anime',
    searchType: 'anilist', contentTypes: ['anime'], priority: 1,
    animeUrl: (id, ep) =>
      `https://player.videasy.to/anime/${id}/${ep}?color=E50914&overlay=true&nextEpisode=true&autoplayNextEpisode=true`,
  },
  // ── Multi-audio ─────────────────────────────────────────────────────────────
  {
    id: 'vidzee', label: 'Captain America',
    searchType: 'tmdb', contentTypes: ['anime'], priority: 8,
    tags: ['Regional', 'Multi audio'],
    movieUrl: (id, lang = 'en') => `https://player.vidzee.wtf/embed/movie/${id}?lang=${lang}`,
    tvUrl:    (id, s, e, lang = 'en') => `https://player.vidzee.wtf/embed/tv/${id}/${s}/${e}?lang=${lang}`,
    animeUrl: (id, ep, lang = 'en') => `https://player.vidzee.wtf/embed/tv/${id}/1/${ep}?lang=${lang}`,
  },
  {
    id: 'vidlove', label: 'Hawkeye',
    searchType: 'tmdb', contentTypes: ['anime'], priority: 16,
    movieUrl: (id) => `https://player.vidlove.cc/embed/movie/${id}`,
    tvUrl:    (id, s, e) => `https://player.vidlove.cc/embed/tv/${id}/${s}/${e}`,
    animeUrl: (id, ep) => `https://player.vidlove.cc/embed/tv/${id}/1/${ep}`,
  },
  {
    id: '1embed', label: 'Spider-Man',
    searchType: 'tmdb', contentTypes: ['anime'], priority: 17,
    movieUrl: (id) => `https://1embed.cc/embed/movie/${id}`,
    tvUrl:    (id, s, e) => `https://1embed.cc/embed/tv/${id}/${s}/${e}`,
    animeUrl: (id, ep) => `https://1embed.cc/embed/tv/${id}/1/${ep}`,
  },
  {
    id: 'cinemaos', label: 'Scarlet Witch',
    searchType: 'tmdb', contentTypes: ['anime'], priority: 7,
    tags: ['Regional', 'Multi audio'],
    movieUrl: (id, lang = 'en') => `https://cinemaos.tech/player/${id}?lang=${lang}`,
    tvUrl:    (id, s, e, lang = 'en') => `https://cinemaos.tech/player/${id}/${s}/${e}?lang=${lang}`,
    animeUrl: (id, ep, lang = 'en') => `https://cinemaos.tech/player/${id}/1/${ep}?lang=${lang}`,
  },
  // ── Anime-only (AniList routing) ────────────────────────────────────────────
  {
    id: 'megaplay-dub', label: 'Star-Lord Dub',
    searchType: 'anilist', contentTypes: ['anime'], priority: 1,
    animeUrl: (id, ep) => `https://megaplay.buzz/stream/ani/${id}/${ep}/dub`,
  },
  {
    id: 'megaplay-sub', label: 'Star-Lord Sub',
    searchType: 'anilist', contentTypes: ['anime'], priority: 2,
    animeUrl: (id, ep) => `https://megaplay.buzz/stream/ani/${id}/${ep}/sub`,
  },
  {
    id: 'vidnest-sub', label: 'Gamora Sub',
    searchType: 'anilist', contentTypes: ['anime'], priority: 3,
    animeUrl: (id, ep) => `https://vidnest.fun/anime/${id}/${ep}/sub`,
  },
  {
    id: 'vidnest-dub', label: 'Gamora Dub',
    searchType: 'anilist', contentTypes: ['anime'], priority: 4,
    animeUrl: (id, ep) => `https://vidnest.fun/anime/${id}/${ep}/dub`,
  },
  {
    id: 'vidnest-hindi', label: 'Gamora Hindi',
    searchType: 'anilist', contentTypes: ['anime'], priority: 5,
    animeUrl: (id, ep) => `https://vidnest.fun/anime/${id}/${ep}/hindi`,
  },
  {
    id: 'vidnest-pahe-sub', label: 'Rocket Sub',
    searchType: 'anilist', contentTypes: ['anime'], priority: 6,
    animeUrl: (id, ep) => `https://vidnest.fun/animepahe/${id}/${ep}/sub`,
  },
  {
    id: 'vidnest-pahe-dub', label: 'Rocket Dub',
    searchType: 'anilist', contentTypes: ['anime'], priority: 7,
    animeUrl: (id, ep) => `https://vidnest.fun/animepahe/${id}/${ep}/dub`,
  },
];

function getProviders(ct: ContentType): ProviderDef[] {
  return PROVIDER_DEFS
    .filter(p => p.contentTypes.includes(ct))
    .filter(p => ct === 'anime' || !UNREACHABLE.has(p.id))
    .sort((a, b) => a.priority - b.priority);
}

function buildUrl(
  p: ProviderDef,
  tmdbId: number,
  anilistId: number | null,
  ct: ContentType,
  s: number,
  e: number,
  lang?: string,
): string {
  const id = p.searchType === 'anilist' ? (anilistId ?? tmdbId) : tmdbId;
  if (ct === 'movie' && p.movieUrl) return p.movieUrl(id, lang);
  if (ct === 'anime' && p.animeUrl) return p.animeUrl(id, e, lang);
  if (ct === 'tv'    && p.tvUrl)    return p.tvUrl(id, s, e, lang);
  if (p.tvUrl)    return p.tvUrl(id, s, e, lang);
  if (p.movieUrl) return p.movieUrl(id, lang);
  return '';
}

// Public-safe shape — only what the UI needs to render provider buttons.
function publicMeta(p: ProviderDef) {
  return { id: p.id, label: p.label, tags: p.tags ?? [] };
}

export const listProviders = (ct: ContentType) => getProviders(ct).map(publicMeta);

export function providerUrl(id: string, ct: ContentType, tmdbId: number, s: number, e: number): string {
  const p = PROVIDER_DEFS.find((d) => d.id === id);
  return p ? buildUrl(p, tmdbId, null, ct, s, e, 'en') : '';
}
