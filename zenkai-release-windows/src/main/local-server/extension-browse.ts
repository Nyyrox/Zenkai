import fs from "node:fs";
import vm from "node:vm";
import { getDynamicBaseUrl } from "./cloudstream-extractor";
import { cloudStreamProviders } from "./cloudstream-providers";
import {
  cs3Runtime,
  type Cs3CatalogItem,
  type Cs3LoadedDetail,
} from "./cs3-runtime";
import {
  extensionRegistry,
  type InstalledExtensionPlugin,
} from "./extension-registry";
import { parseHtml } from "./html-dom";
import { movieBoxResolver } from "./moviebox-resolver";
import {
  fetchOpenSubtitlesByTmdb,
  getTmdbJson,
  resolveImdbId,
} from "./tmdb-subs";
import {
  CHROME_UA,
  type HelperDub,
  type HelperMatchCandidate,
  type HelperStream,
  type HelperStreamResult,
  type HelperSubtitle,
} from "./types";

export interface ExtensionSourceInfo {
  serverId: string;
  name: string;
  iconUrl: string;
  kindLabel: string;
  langCode: string;
  supportedCategories: string[];
  isInstalledExternal: boolean;
  isCs3: boolean;
  isStremio: boolean;
  isJs: boolean;
  supportsMainPageBrowse: boolean;
  loadError?: string;
}

export interface ExtensionFilterOption {
  id: string;
  name: string;
  data: string;
  horizontalImages?: boolean;
  categoryType?: string;
  apiName?: string;
}

export interface ExtensionCatalogItem {
  serverId: string;
  pluginName: string;
  title: string;
  url: string;
  posterUrl: string;
  year: number | null;
  type: string;
  subtitleTag: string;
  qualityTag: string;
  scoreText: string | null;
  isHorizontal: boolean;
  tmdbIdHint: number | null;
  imdbIdHint: string | null;
  apiName?: string;
  dataUrlOverride?: string | null;
}

export interface ExtensionLoadedEpisode {
  season: number;
  episode: number;
  name: string;
  overview: string;
  posterUrl: string;
  runtime: number | null;
  data: string;
  dubStatus: string;
}

export interface ExtensionLoadedDetail {
  serverId: string;
  pluginName: string;
  title: string;
  url: string;
  type: string;
  posterUrl: string;
  backdropUrl: string;
  year: number | null;
  plot: string;
  rating: number | null;
  runtimeMinutes: number | null;
  tags: string[];
  dubStatuses: string[];
  episodes: ExtensionLoadedEpisode[];
  recommendations: ExtensionCatalogItem[];
  directMovieDataUrl: string | null;
  tmdbIdHint: number | null;
  imdbIdHint: string | null;
  apiName?: string;
}

function normalizeCategories(rawTypes: string[]): string[] {
  const out = new Set<string>();
  for (const raw of rawTypes) {
    const l = raw.trim().toLowerCase();
    if (l.startsWith("stremio_cat:movie") || l === "movie" || l === "movies") {
      out.add("Movies");
    } else if (
      l.startsWith("stremio_cat:series") ||
      l === "series" ||
      l === "tv" ||
      l === "tvseries"
    ) {
      out.add("TV Series");
    } else if (l.includes("anime") || l === "ova" || l === "donghua") {
      out.add("Anime");
    } else if (l === "live" || l === "livetv" || l.includes("stremio_cat:tv")) {
      out.add("Live TV");
    } else if (l === "torrent") {
      out.add("Torrents");
    } else if (l === "manga") {
      out.add("Manga");
    } else if (l === "novel") {
      out.add("Novels");
    } else if (l === "asiandrama") {
      out.add("Asian Dramas");
    } else if (l === "cartoon") {
      out.add("Cartoons");
    } else if (l === "documentary") {
      out.add("Documentaries");
    }
  }
  return out.size > 0 ? Array.from(out) : ["Movies", "TV Series"];
}

function cleanCategoryList(raw?: string | string[]): string[] {
  const arr = Array.isArray(raw) ? raw : typeof raw === "string" ? raw.split(",") : [];
  return arr
    .map((c) => c.trim())
    .filter((c) => Boolean(c) && c.toLowerCase() !== "all");
}

function categoryMatchesItemType(itemType: string, category: string): boolean {
  const t = itemType.trim().toLowerCase();
  switch (category) {
    case "Movies":
      return t === "movie";
    case "TV Series":
    case "Asian Dramas":
    case "Cartoons":
      return t === "tv" || t === "series";
    case "Anime":
      return t === "anime";
    case "Live TV":
      return t === "live";
    case "Torrents":
      return t === "torrent";
    case "Manga":
      return t === "manga";
    case "Novels":
      return t === "novel";
    case "Documentaries":
      return t === "movie" || t === "documentary";
    default:
      return true;
  }
}

export function filterItemsByCategories(
  items: ExtensionCatalogItem[],
  categories: string[],
  sourceCategories: string[] = [],
): ExtensionCatalogItem[] {
  const eff = cleanCategoryList(categories);
  if (eff.length === 0 || items.length === 0) return items;
  const strict = items.filter((item) =>
    eff.some((cat) => categoryMatchesItemType(item.type, cat)),
  );
  if (strict.length > 0) return strict;
  const specialty = new Set([
    "Anime",
    "Live TV",
    "Torrents",
    "Asian Dramas",
    "Cartoons",
    "Documentaries",
  ]);
  const sourceSupports = eff.some((cat) =>
    sourceCategories.some((sc) => sc.toLowerCase() === cat.toLowerCase()),
  );
  const allCovered =
    sourceSupports &&
    (sourceCategories.every((sc) => eff.some((c) => c.toLowerCase() === sc.toLowerCase())) ||
      eff.some((c) => specialty.has(c)));
  return allCovered ? items : [];
}

function withPromiseTimeout<T>(p: Promise<T>, ms: number, fallback: T): Promise<T> {
  return Promise.race([
    p,
    new Promise<T>((resolve) => setTimeout(() => resolve(fallback), ms)),
  ]);
}

const BUILTIN_EXTENSION_SOURCES: Array<{
  id: string;
  name: string;
  lang: string;
  categories: string[];
}> = [
  { id: "moviebox", name: "MovieBox", lang: "en", categories: ["Movies", "TV Series", "Anime"] },
  { id: "hdhub4u", name: "HDHub4u", lang: "hi", categories: ["Movies", "TV Series"] },
  { id: "moviesdrive", name: "MoviesDrive", lang: "hi", categories: ["Movies", "TV Series"] },
  { id: "bollyflix", name: "Bollyflix", lang: "hi", categories: ["Movies", "TV Series"] },
  { id: "rogmovies", name: "RogMovies", lang: "hi", categories: ["Movies", "TV Series"] },
];

export function getActiveExtensionSources(includeBuiltins = true): ExtensionSourceInfo[] {
  const installed = extensionRegistry
    .getInstalled()
    .filter((ext) => ext.enabled)
    .map<ExtensionSourceInfo>((ext) => {
      const isCs3 = ext.kind === "cs3_plugin";
      const isStremio = ext.kind === "stremio_addon";
      const isJs =
        ext.kind === "js_video_provider" ||
        ext.kind === "js_manga_plugin" ||
        ext.kind === "js_novel_plugin";
      const badge = isCs3
        ? "CS3"
        : isStremio
          ? "Stremio"
          : isJs
            ? "JS"
            : "Plugin";
      return {
        serverId: ext.serverId,
        name: ext.name,
        iconUrl: ext.iconUrl,
        kindLabel: badge,
        langCode: ext.lang || "en",
        supportedCategories: normalizeCategories(ext.types),
        isInstalledExternal: true,
        isCs3,
        isStremio,
        isJs,
        supportsMainPageBrowse:
          isCs3 ||
          (isStremio && (ext.stremioCatalogs?.length ?? 0) > 0) ||
          isJs,
        loadError: ext.cs3LoadError,
      };
    });

  if (!includeBuiltins) return installed;

  const installedIds = new Set(installed.map((s) => s.serverId.toLowerCase()));
  const builtins: ExtensionSourceInfo[] = BUILTIN_EXTENSION_SOURCES.filter(
    (b) => !installedIds.has(b.id) && !installedIds.has(`cs3_${b.id}`),
  ).map((b) => ({
    serverId: b.id,
    name: b.name,
    iconUrl: "",
    kindLabel: "Built-in",
    langCode: b.lang,
    supportedCategories: b.categories,
    isInstalledExternal: false,
    isCs3: false,
    isStremio: false,
    isJs: false,
    supportsMainPageBrowse: true,
  }));

  return [...installed, ...builtins];
}

async function ensureCs3Ready(ext: InstalledExtensionPlugin): Promise<void> {
  if (cs3Runtime.getCachedApis(ext.serverId).length > 0) return;
  if (!ext.pluginFilePath || !fs.existsSync(ext.pluginFilePath)) {
    throw new Error(`Missing .cs3 file for ${ext.name}`);
  }
  await cs3Runtime.loadPlugin(ext.serverId, ext.pluginFilePath, ext.entryClassName);
}

export async function getExtensionFilters(
  serverId: string,
): Promise<ExtensionFilterOption[]> {
  const ext = extensionRegistry.findInstalledByServerId(serverId);
  if (!ext) {
    return [
      { id: "trending_movie", name: "Trending Movies", data: "trending/movie/week" },
      { id: "popular_movie", name: "Popular Movies", data: "discover/movie?sort_by=popularity.desc" },
      { id: "trending_tv", name: "Trending Series", data: "trending/tv/week" },
    ];
  }

  if (ext.kind === "cs3_plugin") {
    await ensureCs3Ready(ext);
    const apis = cs3Runtime.getCachedApis(ext.serverId);
    const opts: ExtensionFilterOption[] = [];
    for (const api of apis) {
      for (let idx = 0; idx < (api.mainPage?.length ?? 0); idx++) {
        const mp = api.mainPage[idx];
        const baseName = mp.name || (idx === 0 ? "Featured" : `Section ${idx + 1}`);
        opts.push({
          id: `${api.name}::mp_${idx}`,
          name: apis.length > 1 ? `${api.name} · ${baseName}` : baseName,
          data: mp.data ?? "",
          horizontalImages: mp.horizontalImages,
          apiName: api.name,
        });
      }
    }
    return opts;
  }

  if (ext.kind === "stremio_addon") {
    return (ext.stremioCatalogs ?? []).map((cat) => ({
      id: `${cat.type}:${cat.id}`,
      name: cat.name,
      data: `${cat.type}/${cat.id}`,
      categoryType: cat.type,
    }));
  }

  return [{ id: "popular", name: "Popular", data: "popular" }];
}

function buildVmCheerio() {
  return {
    load(html: string) {
      const root = parseHtml(String(html ?? ""));
      const wrap = (nodes: ReturnType<typeof root.select>) => ({
        length: nodes.length,
        text: () => nodes.map((n) => n.text).join(" ").trim(),
        attr: (name: string) => nodes[0]?.attr(name) ?? "",
        first: () => wrap(nodes.slice(0, 1)),
        eq: (idx: number) => wrap(nodes[idx] ? [nodes[idx]] : []),
        find: (sel: string) =>
          wrap(nodes.flatMap((n) => n.select(sel))),
        map: (fn: (_idx: number, el: unknown) => unknown) => {
          const mapped = nodes.map((n, idx) => fn(idx, wrap([n])));
          return { get: () => mapped };
        },
        each: (fn: (idx: number, el: unknown) => void) => {
          nodes.forEach((n, idx) => fn(idx, wrap([n])));
        },
      });
      const jq = (sel: unknown) => {
        if (typeof sel === "string") return wrap(root.select(sel));
        return wrap([]);
      };
      return Object.assign(jq, { html: () => html });
    },
  };
}

async function runJsPluginExport(
  ext: InstalledExtensionPlugin,
  methodCandidates: string[],
  args: unknown[],
): Promise<unknown> {
  const code = fs.readFileSync(ext.pluginFilePath, "utf8");
  const normalized = code
    .replace(/^\s*export\s+default\s+/gm, "module.exports = ")
    .replace(/^\s*export\s+(?:async\s+)?function\s+([A-Za-z0-9_$]+)/gm, "exports.$1 = async function $1");

  const exportsObj: Record<string, unknown> = {};
  const moduleObj = { exports: exportsObj };
  const cheerioShim = buildVmCheerio();
  const sandbox: Record<string, unknown> = {
    module: moduleObj,
    exports: exportsObj,
    cheerio: cheerioShim,
    require: (modName: string) => {
      if (modName === "cheerio") return cheerioShim;
      return {};
    },
    fetch: (input: string, init?: RequestInit) =>
      fetch(input, {
        ...init,
        headers: { "User-Agent": CHROME_UA, ...(init?.headers ?? {}) },
      }),
    btoa: (s: string) => Buffer.from(String(s), "utf8").toString("base64"),
    atob: (s: string) => Buffer.from(String(s), "base64").toString("utf8"),
    console,
    URL,
    URLSearchParams,
    setTimeout,
    clearTimeout,
  };

  vm.createContext(sandbox);
  vm.runInContext(normalized, sandbox, { timeout: 6_000 });
  const exported = (
    moduleObj.exports && Object.keys(moduleObj.exports).length > 0
      ? moduleObj.exports
      : sandbox
  ) as Record<string, unknown>;

  for (const name of methodCandidates) {
    if (typeof exported[name] === "function") {
      return await Promise.race([
        Promise.resolve((exported[name] as (...a: unknown[]) => unknown)(...args)),
        new Promise((_, reject) =>
          setTimeout(() => reject(new Error(`JS plugin ${ext.name}.${name} timed out`)), 15_000),
        ),
      ]);
    }
  }
  return null;
}

function tmdbResultToCatalogItem(
  serverId: string,
  pluginName: string,
  row: Record<string, unknown>,
  fallbackType = "movie",
): ExtensionCatalogItem {
  const mediaType = String(row.media_type ?? fallbackType).toLowerCase() === "tv" ? "tv" : "movie";
  const id = Number(row.id ?? 0);
  const title = String(row.title ?? row.name ?? "").trim();
  const date = String(row.release_date ?? row.first_air_date ?? "");
  const year = /^\d{4}/.test(date) ? Number.parseInt(date.slice(0, 4), 10) : null;
  const poster =
    typeof row.poster_path === "string" && row.poster_path
      ? `https://image.tmdb.org/t/p/w500${row.poster_path}`
      : "";
  const vote = typeof row.vote_average === "number" && row.vote_average > 0
    ? row.vote_average.toFixed(1)
    : null;
  return {
    serverId,
    pluginName,
    title,
    url: `tmdb://${mediaType}/${id}`,
    posterUrl: poster,
    year,
    type: mediaType,
    subtitleTag: mediaType === "tv" ? "Series" : "Movie",
    qualityTag: "",
    scoreText: vote,
    isHorizontal: false,
    tmdbIdHint: id > 0 ? id : null,
    imdbIdHint: null,
  };
}

export async function browseExtension(
  serverId: string,
  filterData = "",
  filterName = "",
  page = 1,
  apiName = "",
  categories: string[] = [],
): Promise<{
  items: ExtensionCatalogItem[];
  sections?: Array<{ name: string; isHorizontal: boolean; items: ExtensionCatalogItem[] }>;
  hasMore: boolean;
  sectionName?: string;
}> {
  const ext = extensionRegistry.findInstalledByServerId(serverId);
  const srcCategories = ext ? normalizeCategories(ext.types) : [];

  if (!ext) {
    // Built-in source browse backed by TMDB
    const endpoint = filterData || "trending/movie/week";
    const join = endpoint.includes("?") ? "&" : "?";
    const data = await getTmdbJson(`${endpoint}${join}page=${page}`);
    const results = Array.isArray(data?.results)
      ? (data.results as Array<Record<string, unknown>>)
      : [];
    const meta = BUILTIN_EXTENSION_SOURCES.find((b) => b.id === serverId);
    const label = meta?.name ?? serverId;
    const typeHint = endpoint.includes("/tv") ? "tv" : "movie";
    const rawItems = results
      .map((r) => tmdbResultToCatalogItem(serverId, label, r, typeHint))
      .filter((it) => Boolean(it.title));
    return {
      items: filterItemsByCategories(rawItems, categories, meta?.categories ?? []),
      hasMore: results.length >= 15,
      sectionName: filterName || label,
    };
  }

  if (ext.kind === "cs3_plugin") {
    await ensureCs3Ready(ext);
    const cachedApis = cs3Runtime.getCachedApis(ext.serverId);
    const matchingApi = apiName
      ? cachedApis.find((a) => a.name.toLowerCase() === apiName.toLowerCase())
      : undefined;
    let rawFilterName = filterName;
    if (apiName && rawFilterName.startsWith(`${apiName} · `)) {
      rawFilterName = rawFilterName.slice(apiName.length + 3);
    } else if (!apiName && rawFilterName.includes(" · ")) {
      const apiMatch = cachedApis.find((a) => rawFilterName.startsWith(`${a.name} · `));
      if (apiMatch) {
        apiName = apiMatch.name;
        rawFilterName = rawFilterName.slice(apiMatch.name.length + 3);
      }
    }
    const defaultMp = (matchingApi ?? cachedApis[0])?.mainPage?.[0];
    const effectiveFilterData = filterData || (rawFilterName ? "" : (defaultMp?.data ?? ""));
    const effectiveFilterName = rawFilterName || (filterData ? "" : (defaultMp?.name ?? ""));
    const res = await cs3Runtime.getMainPage(
      ext.serverId,
      page,
      effectiveFilterData,
      effectiveFilterName,
      apiName,
    );
    const mapCs3Item = (it: (typeof res.items)[number]): ExtensionCatalogItem => ({
      serverId: ext.serverId,
      pluginName: ext.name,
      title: it.title,
      url: it.url,
      posterUrl: it.posterUrl,
      year: it.year,
      type: it.type,
      subtitleTag: it.episodes ? `${it.episodes} eps` : "",
      qualityTag: it.quality,
      scoreText: it.score,
      isHorizontal: false,
      tmdbIdHint: null,
      imdbIdHint: null,
      apiName: it.apiName,
    });
    const rawItems = res.items.map(mapCs3Item);
    const filteredItems = filterItemsByCategories(rawItems, categories, srcCategories);
    const filteredSections = (res.sections ?? [])
      .map((sec) => ({
        name: sec.name,
        isHorizontal: sec.isHorizontal,
        items: filterItemsByCategories(sec.items.map(mapCs3Item), categories, srcCategories),
      }))
      .filter((sec) => sec.items.length > 0);
    return {
      items: filteredItems,
      sections: filteredSections,
      hasMore: res.hasNext,
      sectionName: filterName || filteredSections[0]?.name || ext.name,
    };
  }

  if (ext.kind === "stremio_addon") {
    const base = ext.sourceUrl.replace(/\/+$/, "");
    const firstCat = ext.stremioCatalogs?.[0];
    const [catType, catId] = filterData
      ? filterData.split("/")
      : [firstCat?.type ?? "movie", firstCat?.id ?? "top"];
    const skip = Math.max(0, (page - 1) * 50);
    const catalogUrl =
      skip > 0
        ? `${base}/catalog/${catType}/${catId}/skip=${skip}.json`
        : `${base}/catalog/${catType}/${catId}.json`;
    const resp = await fetch(catalogUrl, {
      headers: { Accept: "application/json", "User-Agent": CHROME_UA },
      signal: AbortSignal.timeout(12_000),
    });
    if (!resp.ok) return { items: [], hasMore: false };
    const json = (await resp.json()) as { metas?: Array<Record<string, unknown>> };
    const metas = Array.isArray(json.metas) ? json.metas : [];
    return {
      items: metas.map((m) => {
        const id = String(m.id ?? "");
        return {
          serverId: ext.serverId,
          pluginName: ext.name,
          title: String(m.name ?? m.title ?? "Untitled"),
          url: `stremio://${String(m.type ?? catType)}/${encodeURIComponent(id)}`,
          posterUrl: String(m.poster ?? ""),
          year: m.releaseInfo ? Number.parseInt(String(m.releaseInfo), 10) || null : null,
          type: String(m.type ?? catType) === "series" ? "tv" : String(m.type ?? catType),
          subtitleTag: String(m.type ?? catType),
          qualityTag: "",
          scoreText: m.imdbRating ? String(m.imdbRating) : null,
          isHorizontal: false,
          tmdbIdHint: null,
          imdbIdHint: id.startsWith("tt") ? id : null,
        };
      }),
      hasMore: metas.length >= 20,
      sectionName: filterName || ext.name,
    };
  }

  if (
    ext.kind === "js_video_provider" ||
    ext.kind === "js_manga_plugin" ||
    ext.kind === "js_novel_plugin"
  ) {
    const raw = await runJsPluginExport(
      ext,
      ["getCatalog", "getHome", "popularManga", "getPopularManga", "popularNovels"],
      [filterData || "popular", page],
    );
    const arr = Array.isArray(raw) ? raw : [];
    return {
      items: arr
        .map((r) => r as Record<string, unknown>)
        .map((r) => ({
          serverId: ext.serverId,
          pluginName: ext.name,
          title: String(r.title ?? r.name ?? "").trim(),
          url: String(r.url ?? r.link ?? r.slug ?? r.id ?? ""),
          posterUrl: String(r.poster ?? r.cover ?? r.image ?? r.posterUrl ?? ""),
          year: typeof r.year === "number" ? r.year : null,
          type: String(r.type ?? (ext.kind === "js_manga_plugin" ? "manga" : ext.kind === "js_novel_plugin" ? "novel" : "movie")),
          subtitleTag: String(r.subtitle ?? ""),
          qualityTag: String(r.quality ?? ""),
          scoreText: null,
          isHorizontal: false,
          tmdbIdHint: null,
          imdbIdHint: null,
        }))
        .filter((it) => Boolean(it.title) && Boolean(it.url)),
      hasMore: arr.length >= 15,
      sectionName: filterName || ext.name,
    };
  }

  return { items: [], hasMore: false };
}

export async function searchExtension(
  serverId: string,
  query: string,
  categories: string[] = [],
): Promise<ExtensionCatalogItem[]> {
  const q = query.trim();
  if (!q) return [];
  const ext = extensionRegistry.findInstalledByServerId(serverId);

  if (!ext) {
    const [multiData, tvData, movieData] = await Promise.all([
      getTmdbJson(`search/multi?query=${encodeURIComponent(q)}&page=1`),
      getTmdbJson(`search/tv?query=${encodeURIComponent(q)}&page=1`),
      getTmdbJson(`search/movie?query=${encodeURIComponent(q)}&page=1`),
    ]);
    const seenKeys = new Set<string>();
    const combined: Array<Record<string, unknown>> = [];
    const pushRows = (rows: unknown, forcedType?: "movie" | "tv") => {
      if (!Array.isArray(rows)) return;
      for (const row of rows as Array<Record<string, unknown>>) {
        const mediaType =
          forcedType ??
          (row.media_type === "movie" || row.media_type === "tv" ? row.media_type : null);
        if (!mediaType) continue;
        const idNum = Number(row.id ?? 0);
        if (!idNum) continue;
        const key = `${mediaType}:${idNum}`;
        if (seenKeys.has(key)) continue;
        seenKeys.add(key);
        combined.push({ ...row, media_type: mediaType });
      }
    };
    pushRows(multiData?.results);
    pushRows(tvData?.results, "tv");
    pushRows(movieData?.results, "movie");

    const meta = BUILTIN_EXTENSION_SOURCES.find((b) => b.id === serverId);
    const label = meta?.name ?? serverId;
    const items = combined
      .slice(0, 24)
      .map((r) => tmdbResultToCatalogItem(serverId, label, r));
    return filterItemsByCategories(items, categories, meta?.categories ?? []);
  }

  const srcCategories = normalizeCategories(ext.types);

  if (ext.kind === "cs3_plugin") {
    await ensureCs3Ready(ext);
    const items = await cs3Runtime.search(ext.serverId, q);
    const mapped = items.map((it) => ({
      serverId: ext.serverId,
      pluginName: ext.name,
      title: it.title,
      url: it.url,
      posterUrl: it.posterUrl,
      year: it.year,
      type: it.type,
      subtitleTag: it.episodes ? `${it.episodes} eps` : "",
      qualityTag: it.quality,
      scoreText: it.score,
      isHorizontal: false,
      tmdbIdHint: null,
      imdbIdHint: null,
      apiName: it.apiName,
    }));
    return filterItemsByCategories(mapped, categories, srcCategories);
  }

  if (ext.kind === "stremio_addon") {
    const base = ext.sourceUrl.replace(/\/+$/, "");
    const searchable = (ext.stremioCatalogs ?? []).filter((c) => c.supportsSearch);
    const out: ExtensionCatalogItem[] = [];
    for (const cat of searchable.slice(0, 3)) {
      try {
        const resp = await fetch(
          `${base}/catalog/${cat.type}/${cat.id}/search=${encodeURIComponent(q)}.json`,
          {
            headers: { Accept: "application/json", "User-Agent": CHROME_UA },
            signal: AbortSignal.timeout(10_000),
          },
        );
        if (!resp.ok) continue;
        const json = (await resp.json()) as { metas?: Array<Record<string, unknown>> };
        for (const m of json.metas ?? []) {
          const id = String(m.id ?? "");
          out.push({
            serverId: ext.serverId,
            pluginName: ext.name,
            title: String(m.name ?? m.title ?? "Untitled"),
            url: `stremio://${String(m.type ?? cat.type)}/${encodeURIComponent(id)}`,
            posterUrl: String(m.poster ?? ""),
            year: m.releaseInfo ? Number.parseInt(String(m.releaseInfo), 10) || null : null,
            type: String(m.type ?? cat.type) === "series" ? "tv" : String(m.type ?? cat.type),
            subtitleTag: String(m.type ?? cat.type),
            qualityTag: "",
            scoreText: m.imdbRating ? String(m.imdbRating) : null,
            isHorizontal: false,
            tmdbIdHint: null,
            imdbIdHint: id.startsWith("tt") ? id : null,
          });
        }
      } catch {}
    }
    return filterItemsByCategories(out, categories, srcCategories);
  }

  if (
    ext.kind === "js_video_provider" ||
    ext.kind === "js_manga_plugin" ||
    ext.kind === "js_novel_plugin"
  ) {
    const raw = await runJsPluginExport(
      ext,
      ["search", "searchManga", "searchNovels"],
      [q, 1],
    );
    const arr = Array.isArray(raw) ? raw : [];
    const mapped = arr
      .map((r) => r as Record<string, unknown>)
      .map((r) => ({
        serverId: ext.serverId,
        pluginName: ext.name,
        title: String(r.title ?? r.name ?? "").trim(),
        url: String(r.url ?? r.link ?? r.slug ?? r.id ?? ""),
        posterUrl: String(r.poster ?? r.cover ?? r.image ?? r.posterUrl ?? ""),
        year: typeof r.year === "number" ? r.year : null,
        type: String(r.type ?? "movie"),
        subtitleTag: String(r.subtitle ?? ""),
        qualityTag: String(r.quality ?? ""),
        scoreText: null,
        isHorizontal: false,
        tmdbIdHint: null,
        imdbIdHint: null,
      }))
      .filter((it) => Boolean(it.title) && Boolean(it.url));
    return filterItemsByCategories(mapped, categories, srcCategories);
  }

  return [];
}

export async function searchOrBrowseAllExtensions(params: {
  query?: string;
  category?: string;
  categories?: string[];
  includeBuiltins?: boolean;
}): Promise<Array<{ source: ExtensionSourceInfo; items: ExtensionCatalogItem[] }>> {
  let sources = getActiveExtensionSources(params.includeBuiltins ?? true);
  const activeCats = cleanCategoryList(
    params.categories?.length ? params.categories : params.category,
  );
  if (activeCats.length > 0) {
    sources = sources.filter((s) =>
      activeCats.some((cat) =>
        s.supportedCategories.some((sc) => sc.toLowerCase() === cat.toLowerCase()),
      ),
    );
  }
  const q = (params.query ?? "").trim();

  const results = await Promise.all(
    sources.map(async (src) => {
      try {
        const items = q
          ? await withPromiseTimeout(searchExtension(src.serverId, q, activeCats), 13_000, [])
          : (await withPromiseTimeout(browseExtension(src.serverId, "", "", 1, "", activeCats), 13_000, { items: [], hasMore: false })).items;
        return { source: src, items: items.slice(0, 20) };
      } catch {
        return { source: src, items: [] as ExtensionCatalogItem[] };
      }
    }),
  );

  return results.filter((sec) => sec.items.length > 0);
}

export async function loadExtensionDetail(
  serverId: string,
  url: string,
  titleHint = "",
  typeHint = "movie",
  apiName = "",
): Promise<ExtensionLoadedDetail> {
  const ext = extensionRegistry.findInstalledByServerId(serverId);

  if (url.startsWith("tmdb://")) {
    const [, typePart, idPart] = /^tmdb:\/\/([^/]+)\/(\d+)/.exec(url) ?? [];
    const tType = typePart === "tv" ? "tv" : "movie";
    const tmdbId = Number.parseInt(idPart ?? "0", 10);
    const json = await getTmdbJson(`/${tType}/${tmdbId}?append_to_response=external_ids`);
    const title = String(json?.title ?? json?.name ?? titleHint);
    const date = String(json?.release_date ?? json?.first_air_date ?? "");
    const year = /^\d{4}/.test(date) ? Number.parseInt(date.slice(0, 4), 10) : null;
    const episodes: ExtensionLoadedEpisode[] = [];

    if (tType === "tv" && tmdbId > 0) {
      const seasonsRaw = Array.isArray(json?.seasons)
        ? (json.seasons as Array<Record<string, unknown>>)
        : [];
      const seasonNumbers = seasonsRaw
        .map((s) => Number(s.season_number ?? 0))
        .filter((n) => Number.isFinite(n) && n >= 1)
        .slice(0, 15);
      const effectiveSeasons = seasonNumbers.length > 0 ? seasonNumbers : [1];
      const seasonPayloads = await Promise.all(
        effectiveSeasons.map((sn) =>
          getTmdbJson(`/tv/${tmdbId}/season/${sn}`).catch(() => null),
        ),
      );
      for (let i = 0; i < effectiveSeasons.length; i++) {
        const sn = effectiveSeasons[i];
        const sData = seasonPayloads[i];
        const epsArr = Array.isArray(sData?.episodes)
          ? (sData.episodes as Array<Record<string, unknown>>)
          : [];
        for (let idx = 0; idx < epsArr.length; idx++) {
          const epObj = epsArr[idx];
          const epNum = Number(epObj.episode_number ?? idx + 1) || idx + 1;
          episodes.push({
            season: sn,
            episode: epNum,
            name: String(epObj.name ?? `Episode ${epNum}`),
            overview: String(epObj.overview ?? ""),
            posterUrl: epObj.still_path
              ? `https://image.tmdb.org/t/p/w342${epObj.still_path}`
              : "",
            runtime: typeof epObj.runtime === "number" ? epObj.runtime : null,
            data: `tmdb://tv/${tmdbId}?s=${sn}&e=${epNum}`,
            dubStatus: "Default",
          });
        }
      }
      if (episodes.length === 0) {
        episodes.push({
          season: 1,
          episode: 1,
          name: "Episode 1",
          overview: "",
          posterUrl: "",
          runtime: null,
          data: `tmdb://tv/${tmdbId}?s=1&e=1`,
          dubStatus: "Default",
        });
      }
    }

    return {
      serverId,
      pluginName: BUILTIN_EXTENSION_SOURCES.find((b) => b.id === serverId)?.name ?? serverId,
      title,
      url,
      type: tType,
      posterUrl: json?.poster_path ? `https://image.tmdb.org/t/p/w500${json.poster_path}` : "",
      backdropUrl: json?.backdrop_path ? `https://image.tmdb.org/t/p/original${json.backdrop_path}` : "",
      year,
      plot: String(json?.overview ?? ""),
      rating: typeof json?.vote_average === "number" ? Number(json.vote_average.toFixed(1)) : null,
      runtimeMinutes: typeof json?.runtime === "number" ? json.runtime : null,
      tags: Array.isArray(json?.genres)
        ? (json.genres as Array<{ name?: string }>).map((g) => g.name || "").filter(Boolean)
        : [],
      dubStatuses: episodes.length > 0 ? ["Default"] : [],
      episodes,
      recommendations: [],
      directMovieDataUrl: tType === "movie" ? `tmdb://${tType}/${tmdbId}` : episodes[0]?.data ?? null,
      tmdbIdHint: tmdbId,
      imdbIdHint:
        typeof (json?.external_ids as Record<string, unknown> | undefined)?.imdb_id === "string"
          ? String((json?.external_ids as Record<string, unknown>).imdb_id)
          : null,
    };
  }

  if (ext?.kind === "cs3_plugin") {
    await ensureCs3Ready(ext);
    const d = await cs3Runtime.loadDetail(ext.serverId, url, apiName);
    return {
      serverId: ext.serverId,
      pluginName: ext.name,
      title: d.title,
      url: d.url,
      type: d.type,
      posterUrl: d.posterUrl,
      backdropUrl: d.backdropUrl || d.posterUrl,
      year: d.year,
      plot: d.plot,
      rating: d.rating,
      runtimeMinutes: d.duration,
      tags: d.tags,
      dubStatuses: d.dubStatuses,
      episodes: d.episodes,
      recommendations: d.recommendations.map((r) => ({
        serverId: ext.serverId,
        pluginName: ext.name,
        title: r.title,
        url: r.url,
        posterUrl: r.posterUrl,
        year: r.year,
        type: r.type,
        subtitleTag: "",
        qualityTag: r.quality,
        scoreText: r.score,
        isHorizontal: false,
        tmdbIdHint: null,
        imdbIdHint: null,
        apiName: r.apiName,
      })),
      directMovieDataUrl: d.directMovieDataUrl,
      tmdbIdHint: d.tmdbIdHint,
      imdbIdHint: d.imdbIdHint,
      apiName: d.apiName,
    };
  }

  if (ext?.kind === "stremio_addon") {
    const match = /^stremio:\/\/([^/]+)\/(.+)$/.exec(url);
    const stremioType = match?.[1] ?? (typeHint === "tv" ? "series" : "movie");
    const stremioId = decodeURIComponent(match?.[2] ?? url);
    const base = ext.sourceUrl.replace(/\/+$/, "");
    let meta: Record<string, unknown> = {};
    try {
      const resp = await fetch(`${base}/meta/${stremioType}/${encodeURIComponent(stremioId)}.json`, {
        headers: { Accept: "application/json", "User-Agent": CHROME_UA },
        signal: AbortSignal.timeout(10_000),
      });
      if (resp.ok) {
        const json = (await resp.json()) as { meta?: Record<string, unknown> };
        meta = json.meta ?? {};
      }
    } catch {}
    const videos = Array.isArray(meta.videos) ? (meta.videos as Array<Record<string, unknown>>) : [];
    return {
      serverId: ext.serverId,
      pluginName: ext.name,
      title: String(meta.name ?? (titleHint || stremioId)),
      url,
      type: stremioType === "series" ? "tv" : "movie",
      posterUrl: String(meta.poster ?? ""),
      backdropUrl: String(meta.background ?? meta.poster ?? ""),
      year: meta.releaseInfo ? Number.parseInt(String(meta.releaseInfo), 10) || null : null,
      plot: String(meta.description ?? ""),
      rating: meta.imdbRating ? Number(meta.imdbRating) : null,
      runtimeMinutes: null,
      tags: Array.isArray(meta.genres) ? meta.genres.map((g) => String(g)) : [],
      dubStatuses: videos.length > 0 ? ["Default"] : [],
      episodes: videos.map((v, idx) => ({
        season: typeof v.season === "number" ? v.season : 1,
        episode: typeof v.episode === "number" ? v.episode : idx + 1,
        name: String(v.title ?? `Episode ${idx + 1}`),
        overview: String(v.overview ?? ""),
        posterUrl: String(v.thumbnail ?? ""),
        runtime: null,
        data: `stremio://${stremioType}/${encodeURIComponent(String(v.id ?? stremioId))}`,
        dubStatus: "Default",
      })),
      recommendations: [],
      directMovieDataUrl: videos.length === 0 ? url : null,
      tmdbIdHint: null,
      imdbIdHint: stremioId.startsWith("tt") ? stremioId : null,
    };
  }

  if (ext?.kind === "js_video_provider") {
    const raw = (await runJsPluginExport(ext, ["load", "getDetails", "getDetail"], [
      url,
      typeHint,
      titleHint,
    ]).catch(() => null)) as Record<string, unknown> | null;
    const rawEps = Array.isArray(raw?.episodes)
      ? (raw?.episodes as Array<Record<string, unknown>>)
      : [];
    const episodes: ExtensionLoadedEpisode[] = rawEps.map((e, idx) => ({
      season: Number(e.season ?? 1) || 1,
      episode: Number(e.episode ?? idx + 1) || idx + 1,
      name: String(e.name ?? e.title ?? `Episode ${idx + 1}`),
      overview: String(e.overview ?? e.description ?? ""),
      posterUrl: String(e.posterUrl ?? e.poster ?? ""),
      runtime: typeof e.runtime === "number" ? e.runtime : null,
      data: String(e.data ?? e.url ?? url),
      dubStatus: String(e.dubStatus ?? "Default"),
    }));
    const detType = String(raw?.type ?? typeHint ?? "movie");
    return {
      serverId: ext.serverId,
      pluginName: ext.name,
      title: String(raw?.title ?? raw?.name ?? (titleHint || url)),
      url,
      type: detType,
      posterUrl: String(raw?.posterUrl ?? raw?.poster ?? ""),
      backdropUrl: String(raw?.backdropUrl ?? raw?.posterUrl ?? ""),
      year: typeof raw?.year === "number" ? raw.year : null,
      plot: String(raw?.plot ?? raw?.description ?? ""),
      rating: typeof raw?.rating === "number" ? raw.rating : null,
      runtimeMinutes: null,
      tags: Array.isArray(raw?.tags) ? raw.tags.map((g) => String(g)) : [],
      dubStatuses: episodes.length > 0 ? ["Default"] : [],
      episodes,
      recommendations: [],
      directMovieDataUrl: episodes.length === 0 ? String(raw?.data ?? raw?.url ?? url) : episodes[0]?.data ?? null,
      tmdbIdHint: null,
      imdbIdHint: null,
    };
  }

  throw new Error(`Unsupported extension source: ${serverId}`);
}

export async function loadExtensionLinks(
  serverId: string,
  data: string,
  proxyBaseOrigin: string,
  apiName = "",
  tmdbId = 0,
  type: "movie" | "tv" = "movie",
  season = 1,
  episode = 1,
  title = "",
): Promise<{
  success: boolean;
  streams: HelperStream[];
  subtitles: HelperSubtitle[];
  error?: string;
}> {
  const wrapProxy = (s: HelperStream): HelperStream => {
    const cleanUrl = s.streamUrl.split("#")[0];
    const needsHeaders = Object.keys(s.headers ?? {}).length > 0;
    const isHls =
      s.format === "hls" ||
      cleanUrl.toLowerCase().includes(".m3u8") ||
      cleanUrl.toLowerCase().includes("/m3u8/");
    const hdrJson = JSON.stringify(s.headers ?? {});
    const fmtParam = s.format ? `&fmt=${encodeURIComponent(s.format.toLowerCase())}` : "";
    const proxied = `${proxyBaseOrigin}/proxy?url=${encodeURIComponent(cleanUrl)}${needsHeaders ? `&headers=${encodeURIComponent(hdrJson)}` : ""}${fmtParam}`;
    return {
      ...s,
      streamUrl: isHls || needsHeaders ? proxied : cleanUrl,
      downloadUrl: (s.downloadUrl || cleanUrl).split("#")[0],
    };
  };

  if (data.startsWith("tmdb://") || !extensionRegistry.findInstalledByServerId(serverId)) {
    const tmdbParsed = /^tmdb:\/\/([^/?]+)\/(\d+)(?:\?(.*))?$/.exec(data);
    const effectiveType: "movie" | "tv" =
      tmdbParsed?.[1] === "tv" ? "tv" : tmdbParsed?.[1] === "movie" ? "movie" : type;
    const effectiveTmdbId =
      tmdbParsed?.[2] ? Number.parseInt(tmdbParsed[2], 10) || tmdbId : tmdbId;
    const tmdbQuery = tmdbParsed?.[3] ? new URLSearchParams(tmdbParsed[3]) : null;
    const effectiveSeason =
      Math.max(1, Number.parseInt(tmdbQuery?.get("s") ?? "", 10) || season);
    const effectiveEpisode =
      Math.max(1, Number.parseInt(tmdbQuery?.get("e") ?? "", 10) || episode);
    let effectiveTitle = title.trim();
    if (!effectiveTitle && effectiveTmdbId > 0) {
      const meta = await getTmdbJson(`/${effectiveType}/${effectiveTmdbId}`).catch(() => null);
      effectiveTitle = String(meta?.title ?? meta?.name ?? "").trim();
    }

    if ((serverId === "moviebox" || serverId === "moviebox-regional") && effectiveTmdbId > 0) {
      const mb = await movieBoxResolver.resolveStream({
        tmdbId: effectiveTmdbId,
        type: effectiveType,
        season: effectiveSeason,
        episode: effectiveEpisode,
        title: effectiveTitle,
        regional: serverId === "moviebox-regional",
      });
      return {
        success: mb.success,
        streams: mb.streams.map(wrapProxy),
        subtitles: mb.subtitles,
        error: mb.error,
      };
    }
    const cs = await cloudStreamProviders.resolveByServer({
      serverId,
      tmdbId: effectiveTmdbId,
      type: effectiveType,
      season: effectiveSeason,
      episode: effectiveEpisode,
      title: effectiveTitle,
    });
    if (!cs) {
      return { success: false, streams: [], subtitles: [], error: `No streams found from ${serverId}` };
    }
    return {
      success: cs.success,
      streams: cs.streams.map(wrapProxy),
      subtitles: cs.subtitles,
      error: cs.error,
    };
  }

  const ext = extensionRegistry.findInstalledByServerId(serverId)!;
  if (ext.kind === "cs3_plugin") {
    await ensureCs3Ready(ext);
    const res = await cs3Runtime.loadLinks(ext.serverId, data, apiName);
    return {
      success: res.streams.length > 0,
      streams: res.streams.map(wrapProxy),
      subtitles: res.subtitles,
      error: res.streams.length === 0 ? `${ext.name} found no playable streams` : undefined,
    };
  }

  if (ext.kind === "stremio_addon") {
    const match = /^stremio:\/\/([^/]+)\/(.+)$/.exec(data);
    const stremioType = match?.[1] ?? (type === "tv" ? "series" : "movie");
    const stremioId = decodeURIComponent(match?.[2] ?? data);
    const base = ext.sourceUrl.replace(/\/+$/, "");
    const resp = await fetch(`${base}/stream/${stremioType}/${encodeURIComponent(stremioId)}.json`, {
      headers: { Accept: "application/json", "User-Agent": CHROME_UA },
      signal: AbortSignal.timeout(15_000),
    });
    if (!resp.ok) {
      return { success: false, streams: [], subtitles: [], error: `Stremio HTTP ${resp.status}` };
    }
    const json = (await resp.json()) as {
      streams?: Array<{
        url?: string;
        name?: string;
        title?: string;
        description?: string;
        behaviorHints?: { proxyHeaders?: { request?: Record<string, string> } };
      }>;
    };
    const streams: HelperStream[] = (json.streams ?? [])
      .filter((s) => typeof s.url === "string" && /^https?:\/\//i.test(s.url))
      .map((s) => {
        const u = s.url!;
        const hdrs = s.behaviorHints?.proxyHeaders?.request ?? {};
        const lower = u.toLowerCase().split("?")[0];
        const fmt = lower.endsWith(".m3u8") ? "hls" : lower.endsWith(".mkv") ? "mkv" : lower.endsWith(".webm") ? "webm" : "mp4";
        const label = (s.name || s.title || s.description || "Stream").replace(/\s+/g, " ").slice(0, 64);
        return wrapProxy({
          quality: label,
          resolutionNum: /2160|4k/i.test(label) ? 2160 : /1080/i.test(label) ? 1080 : 720,
          format: fmt,
          streamUrl: u,
          downloadUrl: u,
          headers: hdrs,
        });
      });

    return {
      success: streams.length > 0,
      streams,
      subtitles: [],
      error: streams.length === 0 ? `${ext.name} returned no direct HTTP streams` : undefined,
    };
  }

  if (ext.kind === "js_video_provider") {
    const raw = await runJsPluginExport(ext, ["getStreams", "loadLinks"], [data, type, season, episode]);
    const arr = Array.isArray(raw) ? raw : [];
    const streams: HelperStream[] = arr
      .map((s) => s as Record<string, unknown>)
      .filter((s) => typeof s.url === "string" && /^https?:\/\//i.test(String(s.url)))
      .map((s) =>
        wrapProxy({
          quality: String(s.quality ?? s.name ?? "Auto"),
          resolutionNum: Number(s.resolution ?? 720) || 720,
          format: String(s.url).toLowerCase().includes(".m3u8") ? "hls" : "mp4",
          streamUrl: String(s.url),
          downloadUrl: String(s.url),
          headers: (s.headers as Record<string, string>) ?? {},
        }),
      );
    return { success: streams.length > 0, streams, subtitles: [] };
  }

  return { success: false, streams: [], subtitles: [], error: `Unsupported extension: ${ext.name}` };
}

export async function syncLiveDomainManifests(): Promise<Record<string, string>> {
  const endpoints = [
    "https://cdn.jsdelivr.net/gh/SaurabhKaperwan/Utils@main/urls.json",
    "https://cdn.jsdelivr.net/gh/phisher98/TVVVV@main/domains.json",
  ];
  const merged: Record<string, string> = {};
  for (const url of endpoints) {
    try {
      const resp = await fetch(url, {
        headers: { "User-Agent": CHROME_UA },
        signal: AbortSignal.timeout(8_000),
      });
      if (!resp.ok) continue;
      const json = (await resp.json()) as Record<string, unknown>;
      for (const [k, v] of Object.entries(json)) {
        if (typeof v === "string" && /^https?:\/\//i.test(v)) {
          merged[k.toLowerCase()] = v.replace(/\/+$/, "");
        }
      }
    } catch {}
  }
  return merged;
}

export function resolveDynamicProviderBase(key: string, fallback = ""): Promise<string> {
  return getDynamicBaseUrl(key, fallback);
}

function normTitleTokens(raw: string): string {
  return raw
    .replace(/\[[^\]]*\]|\([^)]*\)/g, " ")
    .toLowerCase()
    .replace(/&/g, " and ")
    .replace(/[^a-z0-9]+/g, " ")
    .trim();
}

const SEASON_STOP_WORDS = new Set([
  "season",
  "part",
  "cour",
  "arc",
  "movie",
  "ova",
  "special",
  "uncensored",
  "sub",
  "subbed",
  "dub",
  "dubbed",
  "hindi",
  "english",
  "japanese",
  "1st",
  "2nd",
  "3rd",
  "4th",
  "5th",
  "th",
  "st",
  "nd",
  "rd",
]);

function extractSeasonNumber(raw: string): number | null {
  const m1 = raw.match(/\bseason\s*0*(\d{1,2})\b/i);
  if (m1) return Number.parseInt(m1[1], 10);
  const m2 = raw.match(/\b(\d{1,2})(?:st|nd|rd|th)\s*season\b/i);
  if (m2) return Number.parseInt(m2[1], 10);
  const m3 = raw.match(/\bS0*(\d{1,2})\b(?!E\d)/i);
  if (m3) return Number.parseInt(m3[1], 10);
  return null;
}

function stripSeasonAndSubtitle(raw: string): string {
  return raw
    .replace(/\bseason\s*0*\d+\b/gi, " ")
    .replace(/\b\d+(?:st|nd|rd|th)\s*season\b/gi, " ")
    .replace(/\bpart\s*0*\d+\b/gi, " ")
    .replace(/\bcour\s*0*\d+\b/gi, " ")
    .replace(/\[[^\]]*\]|\([^)]*\)/g, " ")
    .replace(/\s{2,}/g, " ")
    .trim();
}

const TITLE_ARTICLE_STOP_WORDS = new Set([
  "the",
  "a",
  "an",
  "of",
  "and",
  "in",
  "on",
  "at",
  "to",
  "for",
]);

function coreTitleTokens(raw: string): string[] {
  const all = normTitleTokens(stripSeasonAndSubtitle(raw))
    .split(" ")
    .filter((w) => w.length > 1 && !SEASON_STOP_WORDS.has(w) && !/^\d+$/.test(w));
  const core = all.filter((w) => !TITLE_ARTICLE_STOP_WORDS.has(w));
  return core.length > 0 ? core : all;
}

export function buildExtensionSearchQueries(cleanTitle: string, customSearchQuery?: string): string[] {
  const out: string[] = [];
  const seen = new Set<string>();
  const add = (q: string) => {
    const clean = q.trim();
    if (!clean) return;
    const key = clean.toLowerCase();
    if (!seen.has(key)) {
      seen.add(key);
      out.push(clean);
    }
  };
  if (customSearchQuery) add(customSearchQuery);
  add(cleanTitle);
  const noSeason = stripSeasonAndSubtitle(cleanTitle);
  add(noSeason);
  const noLeadingArticle = noSeason.replace(/^(?:the|an?)\s+/i, "").trim();
  if (noLeadingArticle && noLeadingArticle.length >= 3) add(noLeadingArticle);
  if (noSeason.includes(":")) {
    const prefix = noSeason.split(":")[0].trim();
    const suffix = noSeason.split(":").slice(1).join(":").trim();
    add(prefix);
    if (suffix && suffix.length >= 4) add(suffix);
  }
  if (cleanTitle.includes(":")) add(cleanTitle.split(":")[0]);
  return out.slice(0, 4);
}

export function scoreTitleMatch(
  candidateTitle: string,
  candidateType: string,
  candidateYear: number | null,
  targetTitle: string,
  targetType: "movie" | "tv" | "anime",
  targetYear?: string | null,
  targetSeason = 1,
  targetAudio?: "sub" | "dub",
): number {
  const cNorm = normTitleTokens(candidateTitle);
  const tNorm = normTitleTokens(targetTitle);
  if (!cNorm || !tNorm) return -1;

  const cCore = coreTitleTokens(candidateTitle);
  const tCore = coreTitleTokens(targetTitle);
  let score = 0;

  if (cNorm === tNorm) {
    score += 110;
  } else if (cNorm.startsWith(`${tNorm} `) || tNorm.startsWith(`${cNorm} `)) {
    score += 75;
  } else if (cNorm.includes(tNorm) || tNorm.includes(cNorm)) {
    score += 55;
  } else if (tCore.length > 0 && cCore.length > 0) {
    const cSet = new Set(cCore);
    const hasToken = (w: string) =>
      cSet.has(w) ||
      (w.length >= 4 && (cSet.has(`${w}s`) || cSet.has(`${w}es`))) ||
      (w.length >= 5 && w.endsWith("s") && cSet.has(w.slice(0, -1)));
    const overlap = tCore.filter(hasToken).length;
    const ratio = overlap / tCore.length;
    const minRatio = tCore.length <= 1 ? 1 : 0.55;
    if (ratio < minRatio) return -1;
    score += Math.round(ratio * 50);
  } else {
    const tTokens = tNorm.split(" ").filter((x) => x.length > 1);
    const cSet = new Set(cNorm.split(" ").filter((x) => x.length > 1));
    const overlap = tTokens.filter((w) => cSet.has(w)).length;
    const ratio = tTokens.length > 0 ? overlap / tTokens.length : 0;
    if (ratio < 0.5) return -1;
    score += Math.round(ratio * 45);
  }

  const wantedSeason = extractSeasonNumber(targetTitle) ?? (targetSeason > 1 ? targetSeason : null);
  const candSeason = extractSeasonNumber(candidateTitle);
  if (wantedSeason !== null && candSeason !== null) {
    if (candSeason === wantedSeason) score += 35;
    else score -= 45;
  }

  if (targetAudio === "dub" && /\b(dub|dubbed|english|hindi|dual)\b/i.test(candidateTitle)) {
    score += 10;
  } else if (targetAudio === "sub" && /\b(sub|subbed|japanese)\b/i.test(candidateTitle)) {
    score += 10;
  }

  const targetYr = targetYear ? Number.parseInt(targetYear, 10) : 0;
  if (targetYr > 1900 && candidateYear && Math.abs(targetYr - candidateYear) <= 1) {
    score += 20;
  }

  const ct = candidateType.toLowerCase();
  if (targetType === "movie" && ct === "movie") score += 12;
  else if (targetType === "tv" && (ct === "tv" || ct === "series")) score += 12;
  else if (targetType === "anime" && (ct === "anime" || ct === "tv" || ct === "series")) score += 12;

  return score;
}

function matchesAudioTag(
  epDubStatus: string,
  wantAudio: "sub" | "dub",
  explicitDubStatus?: string,
): boolean {
  const norm = (epDubStatus || "").trim().toLowerCase();
  if (explicitDubStatus) {
    return norm === explicitDubStatus.trim().toLowerCase();
  }
  if (!norm || norm === "none") return true;
  if (wantAudio === "dub") {
    return !/\b(sub|subbed|jpn|japanese|raw)\b/i.test(norm) || /\b(dub|dubbed|eng|english|hindi|hin|multi|dual)\b/i.test(norm);
  }
  return /\b(sub|subbed|jpn|japanese|raw|multi|dual)\b/i.test(norm) || !/\b(dub|dubbed)\b/i.test(norm);
}

function summarizeSiblingMatchLabel(candTitle: string, activeTitle: string): string {
  const brackets = candTitle.match(/\[([^\]]+)\]|\(([^)]+)\)/g)?.join(" ").replace(/[[\]()]/g, "").trim();
  const baseWords = new Set(coreTitleTokens(activeTitle));
  const diffTokens = candTitle
    .replace(/[[\]()]/g, " ")
    .split(/\s+/)
    .filter((w) => w && !baseWords.has(w.toLowerCase().replace(/[^a-z0-9]/g, "")));
  const suffix = brackets || diffTokens.join(" ").trim();
  if (suffix && suffix.length <= 36) return suffix;
  return candTitle.length > 36 ? `${candTitle.slice(0, 34)}...` : candTitle;
}

const CS3_RESOLVE_CACHE_TTL_MS = 3 * 60 * 1000;
const cs3SearchCache = new Map<string, { ts: number; items: Cs3CatalogItem[] }>();
const cs3DetailCache = new Map<string, { ts: number; detail: Cs3LoadedDetail }>();

function trimResolveCache<T>(cache: Map<string, T>, max = 120): void {
  if (cache.size <= max) return;
  const oldest = cache.keys().next().value;
  if (oldest !== undefined) cache.delete(oldest);
}

async function cachedCs3Search(serverId: string, query: string): Promise<Cs3CatalogItem[]> {
  const key = `${serverId}::${query.trim().toLowerCase()}`;
  const hit = cs3SearchCache.get(key);
  if (hit && Date.now() - hit.ts < CS3_RESOLVE_CACHE_TTL_MS) {
    return hit.items;
  }
  const items = await cs3Runtime.search(serverId, query).catch(() => [] as Cs3CatalogItem[]);
  if (items.length > 0) {
    cs3SearchCache.set(key, { ts: Date.now(), items });
    trimResolveCache(cs3SearchCache);
  }
  return items;
}

async function cachedCs3Detail(
  serverId: string,
  url: string,
  apiName?: string,
): Promise<Cs3LoadedDetail> {
  const key = `${serverId}::${url}::${apiName || ""}`;
  const hit = cs3DetailCache.get(key);
  if (hit && Date.now() - hit.ts < CS3_RESOLVE_CACHE_TTL_MS) {
    return hit.detail;
  }
  const detail = await cs3Runtime.loadDetail(serverId, url, apiName);
  cs3DetailCache.set(key, { ts: Date.now(), detail });
  trimResolveCache(cs3DetailCache);
  return detail;
}

/**
 * Resolves a playable direct stream directly from ANY installed enabled `.cs3`, Stremio, or `.js`
 * extension when selected inside MovieWatchPage or WatchPage server pickers.
 */
export async function resolveExtensionStreamsForTitle(params: {
  serverId: string;
  title: string;
  type: "movie" | "tv" | "anime";
  season?: number;
  episode?: number;
  year?: string | null;
  tmdbId?: number;
  imdbId?: string | null;
  audio?: "sub" | "dub";
  itemUrl?: string;
  apiName?: string;
  dub?: string;
  searchQuery?: string;
}): Promise<HelperStreamResult> {
  const ext = extensionRegistry.findInstalledByServerId(params.serverId);
  const season = Math.max(1, params.season ?? 1);
  const episode = Math.max(1, params.episode ?? 1);
  const cleanTitle = (params.title || "").trim();
  const wantAudio: "sub" | "dub" = params.audio === "dub" ? "dub" : "sub";
  const explicitDub = (params.dub || "").trim();
  const explicitStatus = explicitDub.startsWith("status:") ? explicitDub.slice("status:".length) : "";
  const explicitStreamLang = explicitDub.startsWith("streamlang:")
    ? explicitDub.slice("streamlang:".length)
    : "";
  const explicitItemFromDub = explicitDub.startsWith("item:") ? explicitDub.slice("item:".length) : "";
  const targetItemUrl = (explicitItemFromDub || params.itemUrl || "").trim();

  const makeFailure = (
    msg: string,
    extra: Partial<HelperStreamResult> = {},
  ): HelperStreamResult => ({
    success: false,
    server: params.serverId,
    title: cleanTitle,
    streamUrl: "",
    quality: "Auto",
    format: "mp4",
    dubs: extra.dubs ?? [],
    streams: [],
    subtitles: [],
    headers: {},
    referer: "",
    ...(extra.matches ? { matches: extra.matches } : {}),
    ...(extra.matchedItem ? { matchedItem: extra.matchedItem } : {}),
    error: msg,
  });

  if (!ext || !ext.enabled) {
    const normSrv = params.serverId.trim().toLowerCase();
    if (normSrv === "moviebox" || normSrv === "moviebox-regional") {
      return await movieBoxResolver.resolveStream({
        tmdbId: params.tmdbId ?? 0,
        type: params.type === "tv" ? "tv" : "movie",
        season,
        episode,
        title: cleanTitle,
        year: params.year ?? undefined,
        imdbId: params.imdbId ?? undefined,
        dubId: params.dub ?? null,
        regional: normSrv === "moviebox-regional",
      });
    }
    if (
      normSrv === "hdhub4u" ||
      normSrv === "moviesdrive" ||
      normSrv === "bollyflix" ||
      normSrv === "rogmovies"
    ) {
      const builtinRes = await cloudStreamProviders.resolveByServer({
        serverId: normSrv,
        tmdbId: params.tmdbId ?? 0,
        type: params.type === "tv" ? "tv" : "movie",
        season,
        episode,
        title: cleanTitle,
        imdbId: params.imdbId ?? undefined,
      });
      return (
        builtinRes ??
        makeFailure(`No playable streams found from '${params.serverId}'.`)
      );
    }
    return makeFailure(`Extension '${params.serverId}' is not installed or is disabled.`);
  }
  if (!cleanTitle && !targetItemUrl && !params.searchQuery) {
    return makeFailure("Missing media title for extension search.");
  }

  const tmdbType = params.type === "movie" ? "movie" : "tv";
  const resolvedImdb =
    params.imdbId && params.imdbId.startsWith("tt")
      ? params.imdbId
      : params.tmdbId && params.tmdbId > 0
        ? await resolveImdbId(params.tmdbId, tmdbType)
        : null;

  let streams: HelperStream[] = [];
  let subtitles: HelperSubtitle[] = [];
  let matchedTitle = cleanTitle || params.searchQuery || "";
  let matchedItem: HelperStreamResult["matchedItem"] = undefined;
  let dubs: HelperDub[] = [];
  let matches: HelperMatchCandidate[] = [];

  if (ext.kind === "stremio_addon") {
    if (resolvedImdb && !targetItemUrl && !params.searchQuery) {
      const targetUrl =
        params.type === "movie"
          ? `stremio://movie/${resolvedImdb}`
          : `stremio://series/${resolvedImdb}:${season}:${episode}`;
      const res = await loadExtensionLinks(
        ext.serverId,
        targetUrl,
        "",
        "",
        params.tmdbId ?? 0,
        tmdbType,
        season,
        episode,
        cleanTitle,
      );
      streams = res.streams;
      subtitles = res.subtitles;
      if (streams.length > 0) {
        matchedItem = { title: cleanTitle, url: targetUrl };
      }
    }
    if (streams.length === 0 || targetItemUrl || params.searchQuery) {
      const queries = buildExtensionSearchQueries(cleanTitle, params.searchQuery);
      const hitMap = new Map<string, ExtensionCatalogItem>();
      for (const q of queries.slice(0, 2)) {
        const list = await searchExtension(ext.serverId, q).catch(() => []);
        for (const h of list) if (!hitMap.has(h.url)) hitMap.set(h.url, h);
        if (hitMap.size >= 6) break;
      }
      const queryTarget = params.searchQuery?.trim() || cleanTitle;
      const ranked = Array.from(hitMap.values())
        .map((h) => ({
          item: h,
          score: scoreTitleMatch(h.title, h.type, h.year, queryTarget, params.type, params.year, season, wantAudio),
        }))
        .filter((x) => x.score >= 0 || Boolean(params.searchQuery))
        .sort((a, b) => b.score - a.score);

      matches = ranked.slice(0, 15).map((r) => ({
        title: r.item.title,
        url: r.item.url,
        posterUrl: r.item.posterUrl,
        year: r.item.year,
        type: r.item.type,
        subtitleTag: r.item.subtitleTag,
        qualityTag: r.item.qualityTag,
        apiName: r.item.apiName,
        score: r.score,
        selected: r.item.url === targetItemUrl,
      }));

      const tryList = targetItemUrl
        ? [
            {
              item: ranked.find((r) => r.item.url === targetItemUrl)?.item ?? {
                serverId: ext.serverId,
                pluginName: ext.name,
                title: cleanTitle,
                url: targetItemUrl,
                posterUrl: "",
                year: null,
                type: tmdbType,
                subtitleTag: "",
                qualityTag: "",
                scoreText: null,
                isHorizontal: false,
                tmdbIdHint: null,
                imdbIdHint: null,
                apiName: params.apiName,
              },
              score: 999,
            },
          ]
        : ranked.slice(0, 3);

      for (const cand of tryList) {
        try {
          const detail = await loadExtensionDetail(
            ext.serverId,
            cand.item.url,
            cand.item.title,
            cand.item.type,
            cand.item.apiName ?? "",
          );
          const hasMultiSeasons = new Set(detail.episodes.map((e) => e.season)).size > 1;
          const ep =
            params.type === "movie"
              ? null
              : detail.episodes.find((e) => (hasMultiSeasons ? e.season === season : true) && e.episode === episode) ??
                detail.episodes.find((e) => e.episode === episode) ??
                (episode === 1 ? detail.episodes[0] : undefined) ??
                null;
          const dataTarget = ep?.data || detail.directMovieDataUrl || detail.url;
          if (!dataTarget) continue;
          const res = await loadExtensionLinks(
            ext.serverId,
            dataTarget,
            "",
            detail.apiName ?? "",
            params.tmdbId ?? 0,
            tmdbType,
            season,
            episode,
            detail.title,
          );
          if (res.streams.length > 0) {
            streams = res.streams;
            subtitles = res.subtitles;
            matchedTitle = detail.title || cleanTitle;
            matchedItem = {
              title: matchedTitle,
              url: cand.item.url,
              apiName: detail.apiName ?? cand.item.apiName,
              episodeLabel: ep ? `S${ep.season || 1}E${ep.episode}` : undefined,
            };
            matches = matches.map((m) => ({ ...m, selected: m.url === cand.item.url }));
            break;
          }
        } catch {}
      }
    }
  } else if (ext.kind === "cs3_plugin") {
    await ensureCs3Ready(ext);
    const queryTarget = params.searchQuery?.trim() || cleanTitle;
    const queries = buildExtensionSearchQueries(cleanTitle, params.searchQuery);
    const hitMap = new Map<string, Cs3CatalogItem>();
    const addHits = (list: Cs3CatalogItem[]) => {
      for (const it of list) {
        if (it.url && !hitMap.has(it.url)) hitMap.set(it.url, it);
      }
    };

    if (queries[0]) {
      addHits(await cachedCs3Search(ext.serverId, queries[0]));
    }
    const rankNow = () =>
      Array.from(hitMap.values())
        .map((it) => ({
          item: it,
          score: scoreTitleMatch(it.title, it.type, it.year, queryTarget, params.type, params.year, season, wantAudio),
        }))
        .filter((x) => (params.searchQuery ? x.score >= -20 : x.score >= 0))
        .sort((a, b) => b.score - a.score);

    let ranked = rankNow();
    const needsFallbackQuery =
      queries.length > 1 &&
      (ranked.length < 2 || (ranked[0]?.score ?? -1) < 75 || extractSeasonNumber(queryTarget) !== null);
    if (needsFallbackQuery) {
      for (const fallbackQ of queries.slice(1)) {
        addHits(await cachedCs3Search(ext.serverId, fallbackQ));
        ranked = rankNow();
        if (ranked.length >= 4 && (ranked[0]?.score ?? 0) >= 65) break;
      }
    }

    matches = ranked.slice(0, 15).map((r) => ({
      title: r.item.title,
      url: r.item.url,
      posterUrl: r.item.posterUrl,
      year: r.item.year,
      type: r.item.type,
      subtitleTag: r.item.episodes ? `${r.item.episodes} eps` : "",
      qualityTag: r.item.quality,
      apiName: r.item.apiName,
      score: r.score,
      selected: r.item.url === targetItemUrl,
    }));

    const tryList = targetItemUrl
      ? [
          {
            item: ranked.find((r) => r.item.url === targetItemUrl)?.item ?? {
              title: cleanTitle || "Selected Show",
              url: targetItemUrl,
              apiName: params.apiName || "",
              type: tmdbType,
              posterUrl: "",
              year: null,
              quality: "",
              score: null,
              episodes: null,
            },
            score: 999,
          },
        ]
      : ranked.slice(0, 4);

    for (const cand of tryList) {
      try {
        const detail = await cachedCs3Detail(ext.serverId, cand.item.url, cand.item.apiName);
        let dataTarget = "";
        let pickedEp: (typeof detail.episodes)[number] | undefined;
        let activeDubStatus = "";

        const statusOptions = Array.from(
          new Set(
            [
              ...(detail.dubStatuses ?? []),
              ...detail.episodes.map((e) => e.dubStatus),
            ]
              .map((s) => (s || "").trim())
              .filter((s) => Boolean(s) && s.toLowerCase() !== "none"),
          ),
        );

        if (params.type === "movie" && detail.directMovieDataUrl) {
          dataTarget = detail.directMovieDataUrl;
        } else if (detail.episodes.length > 0) {
          const audioMatched = detail.episodes.filter((ep) =>
            matchesAudioTag(ep.dubStatus, wantAudio, explicitStatus || undefined),
          );
          const pool = audioMatched.length > 0 ? audioMatched : detail.episodes;
          const hasMultiSeasons = new Set(pool.map((e) => e.season || 1)).size > 1;
          pickedEp =
            (hasMultiSeasons
              ? pool.find((e) => (e.season || 1) === season && e.episode === episode)
              : undefined) ??
            pool.find((e) => (e.season || 1) === season && e.episode === episode) ??
            pool.find((e) => e.episode === episode) ??
            (episode > 0 && episode <= pool.length ? pool[episode - 1] : undefined) ??
            (episode === 1 ? pool[0] : undefined);
          dataTarget = pickedEp?.data ?? (detail.directMovieDataUrl || "");
          activeDubStatus =
            pickedEp?.dubStatus && pickedEp.dubStatus !== "None"
              ? pickedEp.dubStatus
              : explicitStatus || statusOptions[0] || "";
        } else {
          dataTarget = detail.directMovieDataUrl ?? detail.url;
        }
        if (!dataTarget) continue;

        const linksRes = await cs3Runtime.loadLinks(
          ext.serverId,
          dataTarget,
          detail.apiName || cand.item.apiName,
        );
        if (linksRes.streams.length > 0) {
          streams = linksRes.streams;
          subtitles = linksRes.subtitles;
          matchedTitle = detail.title || cand.item.title || cleanTitle;
          matchedItem = {
            title: matchedTitle,
            url: cand.item.url,
            apiName: detail.apiName || cand.item.apiName,
            episodeLabel: pickedEp
              ? `S${pickedEp.season || 1}E${pickedEp.episode}${activeDubStatus ? ` · ${activeDubStatus}` : ""}`
              : undefined,
            dubStatus: activeDubStatus || undefined,
          };

          // Build MovieBox-style dubs list from detail dubStatuses + sibling title entries + stream audio tags
          const dubEntries: HelperDub[] = [];
          const seenDubIds = new Set<string>();
          for (const status of statusOptions) {
            const id = `status:${status}`;
            if (!seenDubIds.has(id)) {
              seenDubIds.add(id);
              dubEntries.push({
                id,
                label: status,
                selected: Boolean(activeDubStatus && status.toLowerCase() === activeDubStatus.toLowerCase()),
              });
            }
          }

          // Include sibling search hits that represent alternate audio/edition entries of this title
          const activeCore = new Set(coreTitleTokens(matchedTitle));
          for (const sib of ranked) {
            if (dubEntries.length >= 10) break;
            if (sib.item.url === cand.item.url) continue;
            const sibCore = coreTitleTokens(sib.item.title);
            const common = sibCore.filter((w) => activeCore.has(w)).length;
            if (activeCore.size > 0 && common / activeCore.size < 0.7) continue;
            const label = summarizeSiblingMatchLabel(sib.item.title, matchedTitle);
            if (!label || label.toLowerCase() === matchedTitle.toLowerCase()) continue;
            const id = `item:${sib.item.url}`;
            if (!seenDubIds.has(id)) {
              seenDubIds.add(id);
              dubEntries.push({
                id,
                label,
                selected: false,
                detailPath: sib.item.url,
                apiName: sib.item.apiName,
              });
            }
          }

          // If multiple audio languages live inside streams themselves (e.g. Hindi + English mirrors),
          // prioritize or expose them as dub switches too
          const streamLangs = Array.from(
            new Set(streams.map((s) => (s.audioLang || "").trim()).filter(Boolean)),
          );
          if (streamLangs.length > 1) {
            for (const lang of streamLangs) {
              if (!dubEntries.some((d) => d.label.toLowerCase() === lang.toLowerCase())) {
                const id = `streamlang:${lang}`;
                dubEntries.push({
                  id,
                  label: lang,
                  selected: explicitStreamLang
                    ? explicitStreamLang.toLowerCase() === lang.toLowerCase()
                    : wantAudio === "dub"
                      ? /english|hindi|dub/i.test(lang)
                      : /japanese|sub/i.test(lang),
                });
              }
            }
          }

          if (explicitStreamLang) {
            const preferred = streams.filter(
              (s) => s.audioLang?.toLowerCase() === explicitStreamLang.toLowerCase(),
            );
            const rest = streams.filter(
              (s) => s.audioLang?.toLowerCase() !== explicitStreamLang.toLowerCase(),
            );
            if (preferred.length > 0) streams = [...preferred, ...rest];
          }

          dubs = dubEntries;
          matches = matches.map((m) => ({ ...m, selected: m.url === cand.item.url }));
          if (!matches.some((m) => m.url === cand.item.url)) {
            matches.unshift({
              title: matchedTitle,
              url: cand.item.url,
              posterUrl: detail.posterUrl || undefined,
              year: detail.year,
              type: detail.type,
              apiName: detail.apiName || cand.item.apiName,
              score: cand.score,
              selected: true,
            });
          }
          break;
        }
      } catch {}
    }
  } else if (ext.kind === "js_video_provider") {
    const queryTarget = params.searchQuery?.trim() || cleanTitle;
    const queries = buildExtensionSearchQueries(cleanTitle, params.searchQuery);
    const hitMap = new Map<string, ExtensionCatalogItem>();
    for (const q of queries.slice(0, 2)) {
      const list = await searchExtension(ext.serverId, q).catch(() => []);
      for (const h of list) if (!hitMap.has(h.url)) hitMap.set(h.url, h);
      if (hitMap.size >= 6) break;
    }
    const ranked = Array.from(hitMap.values())
      .map((h) => ({
        item: h,
        score: scoreTitleMatch(h.title, h.type, h.year, queryTarget, params.type, params.year, season, wantAudio),
      }))
      .filter((x) => (params.searchQuery ? x.score >= -20 : x.score >= 0))
      .sort((a, b) => b.score - a.score);

    matches = ranked.slice(0, 15).map((r) => ({
      title: r.item.title,
      url: r.item.url,
      posterUrl: r.item.posterUrl,
      year: r.item.year,
      type: r.item.type,
      subtitleTag: r.item.subtitleTag,
      qualityTag: r.item.qualityTag,
      apiName: r.item.apiName,
      score: r.score,
      selected: r.item.url === targetItemUrl,
    }));

    const tryList = targetItemUrl
      ? [
          {
            item: ranked.find((r) => r.item.url === targetItemUrl)?.item ?? {
              serverId: ext.serverId,
              pluginName: ext.name,
              title: cleanTitle || "Selected Show",
              url: targetItemUrl,
              posterUrl: "",
              year: null,
              type: tmdbType,
              subtitleTag: "",
              qualityTag: "",
              scoreText: null,
              isHorizontal: false,
              tmdbIdHint: null,
              imdbIdHint: null,
              apiName: params.apiName,
            },
            score: 999,
          },
        ]
      : ranked.slice(0, 3);

    for (const cand of tryList) {
      try {
        const res = await loadExtensionLinks(
          ext.serverId,
          cand.item.url,
          "",
          "",
          params.tmdbId ?? 0,
          tmdbType,
          season,
          episode,
          cand.item.title,
        );
        if (res.streams.length > 0) {
          streams = res.streams;
          subtitles = res.subtitles;
          matchedTitle = cand.item.title || cleanTitle;
          matchedItem = {
            title: matchedTitle,
            url: cand.item.url,
            apiName: cand.item.apiName,
            episodeLabel: params.type === "movie" ? undefined : `S${season}E${episode}`,
          };
          matches = matches.map((m) => ({ ...m, selected: m.url === cand.item.url }));
          break;
        }
      } catch {}
    }
  }

  if (streams.length === 0) {
    return makeFailure(
      `${ext.name} found no playable streams for '${params.searchQuery || cleanTitle}'.`,
      { matches, dubs, matchedItem },
    );
  }

  if (subtitles.length === 0 && (params.tmdbId || resolvedImdb)) {
    subtitles = await fetchOpenSubtitlesByTmdb(
      params.tmdbId ?? 0,
      tmdbType,
      season,
      episode,
      resolvedImdb,
    ).catch(() => []);
  }

  if (!explicitStreamLang) {
    streams.sort((a, b) => (b.resolutionNum || 0) - (a.resolutionNum || 0));
  }
  const best = streams[0];
  const extSuffix =
    best.format === "mkv" ? "mkv" : best.format === "webm" ? "webm" : best.format === "hls" ? "ts" : "mp4";
  const epSuffix =
    params.type === "movie"
      ? params.year
        ? `(${params.year})`
        : ""
      : `S${String(season).padStart(2, "0")}E${String(episode).padStart(2, "0")}`;

  const formattedStreams: HelperStream[] = streams.map((s) => ({
    ...s,
    downloadFileName:
      s.downloadFileName ||
      [matchedTitle, epSuffix, `[${s.quality || "Auto"}]`].filter(Boolean).join(" ") + `.${extSuffix}`,
  }));

  return {
    success: true,
    server: ext.serverId,
    title: matchedTitle,
    streamUrl: formattedStreams[0].streamUrl,
    downloadUrl: formattedStreams[0].downloadUrl || formattedStreams[0].streamUrl,
    downloadFileName: formattedStreams[0].downloadFileName,
    quality: formattedStreams[0].quality || "Auto",
    format: formattedStreams[0].format || "mp4",
    dubs,
    streams: formattedStreams,
    subtitles,
    headers: formattedStreams[0].headers ?? {},
    referer: formattedStreams[0].headers?.Referer ?? "",
    matches,
    matchedItem,
  };
}
