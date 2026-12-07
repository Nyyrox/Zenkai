import { describe, expect, it } from "vitest";
import {
  listProviders,
  providerUrl,
} from "../../src/renderer/src/lib/providers";

const EMBEDS = [
  "vidsrc-su",
  "cineverse",
  "vidbolt",
  "vidout",
  "vidlink",
  "videasy",
  "vidzee",
  "smashystream",
  "vidsrc-pm",
  "vidup",
  "vidcore",
  "vidsrc-ru",
  "vidlove",
  "1embed",
  "cinesrc",
  "primesrc",
  "cinemaos",
  "nontongo",
  "vidnest-tv",
  "moviebox-regional",
];

describe("movie/TV provider list", () => {
  it("matches APK-style direct servers cleanly", () => {
    const movieIds = listProviders("movie").map((p) => p.id);
    const tvIds = listProviders("tv").map((p) => p.id);
    expect(movieIds).toEqual(["moviebox", "hdhub4u", "moviesdrive", "bollyflix", "rogmovies"]);
    expect(tvIds).toEqual(["moviebox", "hdhub4u", "moviesdrive", "bollyflix", "rogmovies"]);
  });

  it("excludes embed and regional duplicate servers from movie/TV", () => {
    const ids = listProviders("movie").map((p) => p.id);
    for (const emb of EMBEDS) expect(ids).not.toContain(emb);
  });

  it("keeps anime providers untouched", () => {
    const ids = listProviders("anime").map((p) => p.id);
    expect(ids).toContain("cinemaos");
    expect(ids).toContain("megaplay-sub");
  });

  it("builds direct stream urls for moviebox and direct scrapers", () => {
    expect(providerUrl("moviebox", "movie", 550, 1, 1)).toBe(
      "/api/movies/stream?id=550&type=movie",
    );
    expect(providerUrl("hdhub4u", "tv", 1399, 1, 2)).toBe(
      "/api/movies/stream?id=1399&type=tv&s=1&e=2&server=hdhub4u",
    );
  });
});
