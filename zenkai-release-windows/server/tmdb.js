// Centralized TMDB Client for Zenkai
// Performs server-side TMDB fetching using environment variables:
// - TMDB_API_KEY
// - TMDB_BEARER_TOKEN (or TMDB_API_READ_ACCESS_TOKEN)

const UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
export const TMDB_API_BASE = "https://api.themoviedb.org/3";
export const TMDB_ALT_API_BASE = "https://api.tmdb.org/3";
export const TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p";
export const TMDB_FALLBACK = "";
export const DEFAULT_TMDB_BEARER_TOKEN = "";
export const DEFAULT_TMDB_API_KEY = "";

/**
 * Fetch from TMDB server-side using official v3 API (Bearer Token + API Key).
 * @param {string} endpoint - e.g. "trending/movie/week" or "/tv/269?append_to_response=images"
 * @param {object} [env] - runtime environment
 */
export async function tmdbFetch(endpoint, env = null) {
  const token =
    env?.TMDB_BEARER_TOKEN ||
    env?.TMDB_API_READ_ACCESS_TOKEN ||
    env?.TMDB_READ_ACCESS_TOKEN ||
    (typeof process !== "undefined" && (process.env?.TMDB_BEARER_TOKEN || process.env?.TMDB_API_READ_ACCESS_TOKEN)) ||
    DEFAULT_TMDB_BEARER_TOKEN;

  const apiKey =
    env?.TMDB_API_KEY ||
    env?.TMDB_KEY ||
    (typeof process !== "undefined" && (process.env?.TMDB_API_KEY || process.env?.TMDB_KEY)) ||
    DEFAULT_TMDB_API_KEY;

  if (!token && !apiKey) {
    throw new Error("TMDB credentials not configured. Set TMDB_API_KEY and TMDB_BEARER_TOKEN in .env.");
  }

  let clean = endpoint.startsWith("http")
    ? endpoint.replace(/^https?:\/\/[^\/]+(?:\/3|\/api\/tmdb)?\/?/, "")
    : endpoint.replace(/^\/+/, "");

  const sep = clean.includes("?") ? "&" : "?";
  const hasKey = clean.includes("api_key=");
  const suffix = apiKey ? `/${clean}${hasKey ? "" : `${sep}api_key=${apiKey}`}` : `/${clean}`;
  const tmdbHosts = [TMDB_ALT_API_BASE, TMDB_API_BASE];

  for (let attempt = 0; attempt < 2; attempt++) {
    const timeoutMs = attempt === 0 ? 5000 : 8000;
    const controllers = tmdbHosts.map(() => new AbortController());
    const timers = controllers.map((c) => setTimeout(() => c.abort(), timeoutMs));
    try {
      const winner = await Promise.any(
        tmdbHosts.map(async (host, idx) => {
          const headers = {
            Accept: "application/json",
            "User-Agent": UA,
          };
          if (token) headers.Authorization = `Bearer ${token}`;
          const res = await fetch(`${host}${suffix}`, {
            headers,
            signal: controllers[idx].signal,
          });
          if (!res.ok) {
            throw new Error(`TMDB HTTP ${res.status}`);
          }
          return await res.json();
        }),
      );
      controllers.forEach((c) => c.abort());
      return winner;
    } catch (_e) {
      // retry once before failing
    } finally {
      timers.forEach(clearTimeout);
    }
  }

  throw new Error(`TMDB fetch failed for ${endpoint}`);
}
