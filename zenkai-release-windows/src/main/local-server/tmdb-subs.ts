// @ts-expect-error JS module resolved cleanly by Vite bundler
import { tmdbFetch } from "../../../server/tmdb.js";
import { CHROME_UA, type HelperSubtitle } from "./types";

const OPENSUBTITLES_V3 = "https://opensubtitles-v3.strem.io/subtitles";

const LANGUAGE_MAP: Array<[string[], string]> = [
  [["en", "eng"], "English"],
  [["es", "spa", "esla"], "Spanish"],
  [["fr", "fre", "fra"], "French"],
  [["de", "ger", "deu"], "German"],
  [["it", "ita"], "Italian"],
  [["pt", "por", "pob", "ptbr"], "Portuguese"],
  [["ar", "ara"], "Arabic"],
  [["ru", "rus"], "Russian"],
  [["hi", "hin"], "Hindi"],
  [["ja", "jpn"], "Japanese"],
  [["ko", "kor"], "Korean"],
  [["zh", "chi", "zho", "mandarin"], "Chinese"],
  [["id", "ind"], "Indonesian"],
  [["th", "tha"], "Thai"],
  [["vi", "vie"], "Vietnamese"],
  [["tr", "tur"], "Turkish"],
  [["pl", "pol"], "Polish"],
  [["nl", "dut", "nld"], "Dutch"],
  [["ta", "tam"], "Tamil"],
  [["te", "tel"], "Telugu"],
  [["ml", "mal"], "Malayalam"],
  [["bn", "ben"], "Bengali"],
];

export function normalizeLanguage(raw: string): string {
  const k = raw.trim().toLowerCase();
  for (const [keys, label] of LANGUAGE_MAP) {
    if (keys.includes(k) || keys.some((prefix) => prefix.length > 2 && k.startsWith(prefix))) {
      return label;
    }
    if (k.startsWith(label.toLowerCase())) return label;
  }
  const clean = raw.trim();
  return clean ? clean.charAt(0).toUpperCase() + clean.slice(1) : "English";
}

export async function getTmdbJson(endpoint: string): Promise<Record<string, unknown> | null> {
  try {
    return (await tmdbFetch(endpoint)) as Record<string, unknown>;
  } catch {
    return null;
  }
}

export async function resolveImdbId(tmdbId: number, type: string): Promise<string | null> {
  if (tmdbId <= 0) return null;
  const targetType = type.toLowerCase() === "tv" ? "tv" : "movie";
  const data = await getTmdbJson(`/${targetType}/${tmdbId}/external_ids`);
  const imdb = typeof data?.imdb_id === "string" ? data.imdb_id.trim() : "";
  return imdb.startsWith("tt") ? imdb : null;
}

export async function fetchOpenSubtitlesByTmdb(
  tmdbId: number,
  type: string,
  season = 1,
  episode = 1,
  imdbId?: string | null,
): Promise<HelperSubtitle[]> {
  const targetType = type.toLowerCase() === "tv" ? "tv" : "movie";
  const resolvedImdb =
    imdbId && imdbId.startsWith("tt")
      ? imdbId
      : await resolveImdbId(tmdbId, targetType);
  if (!resolvedImdb) return [];

  const osUrl =
    targetType === "movie"
      ? `${OPENSUBTITLES_V3}/movie/${resolvedImdb}.json`
      : `${OPENSUBTITLES_V3}/series/${resolvedImdb}:${season}:${episode}.json`;

  try {
    const resp = await fetch(osUrl, {
      headers: {
        Accept: "application/json",
        "User-Agent": CHROME_UA,
        Referer: "https://opensubtitles.org/",
      },
      signal: AbortSignal.timeout(4500),
    });
    if (!resp.ok) return [];
    const data = (await resp.json()) as {
      subtitles?: Array<{ id?: string; url?: string; lang?: string }>;
    };
    const arr = Array.isArray(data?.subtitles) ? data.subtitles.slice(0, 60) : [];
    const counts = new Map<string, number>();
    const seenUrls = new Set<string>();
    const list: HelperSubtitle[] = [];

    for (let i = 0; i < arr.length; i++) {
      const obj = arr[i];
      const subUrl = (obj?.url ?? "").trim();
      if (!subUrl || seenUrls.has(subUrl)) continue;
      seenUrls.add(subUrl);
      const language = normalizeLanguage(obj?.lang || "eng");
      const count = (counts.get(language) ?? 0) + 1;
      counts.set(language, count);
      list.push({
        id: obj?.id || `os_${i}`,
        label: count > 1 ? `${language} #${count}` : language,
        language,
        url: subUrl,
        source: "OpenSubtitles",
      });
    }
    return list;
  } catch {
    return [];
  }
}
