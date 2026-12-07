import fs from "node:fs";
import http from "node:http";
import os from "node:os";
import path from "node:path";
import { afterAll, describe, expect, it, vi } from "vitest";
import { verifyMediaFileIntegrity } from "../../src/main/downloads/hls-download";
import { sanitizeDownloadFilename } from "../../src/renderer/src/lib/download";
import {
  applyExtensionRequestHeaders,
  applyExtensionResponseHeaders,
  EXTENSION_VERSION,
  resolveExtensionHeadersForUrl,
} from "../../src/main/extension-rules";
import { parseHtml } from "../../src/main/local-server/html-dom";
import { unpackDeanEdwards } from "../../src/main/local-server/cloudstream-extractor";
import {
  buildExtensionSearchQueries,
  loadExtensionDetail,
  scoreTitleMatch,
} from "../../src/main/local-server/extension-browse";
import {
  buildProxyUrl,
  localServer,
  rewriteM3u8,
} from "../../src/main/local-server/http-server";
import { movieBoxResolver } from "../../src/main/local-server/moviebox-resolver";
import { ALLOWED_ORIGINS, WEB_URL } from "../../src/shared/config";
import { listProviders, providerUrl } from "../../src/renderer/src/lib/providers";
import { loadExtensionItemLinks } from "../../src/renderer/src/services/extensions";
import { fetchProviders } from "../../src/renderer/src/services/movies";

describe("Built-in Companion v1.3.0 header & CORS rules", () => {
  it("applies ExoPlayerLib UA and strips Referer/Origin on aoneroom & bcdn.hakunaymatata", () => {
    for (const url of [
      "https://bcdn.hakunaymatata.com/resource/video.mp4",
      "https://api3.aoneroom.com/wefeed-mobile-bff/test",
    ]) {
      const req = applyExtensionRequestHeaders(url, "media", "file:///app", {
        Referer: "https://evil.example/",
        Origin: "https://evil.example",
      });
      expect(req.changed).toBe(true);
      expect(req.requestHeaders["User-Agent"]).toBe("ExoPlayerLib/2.19.1");
      expect(req.requestHeaders.Referer).toBeUndefined();
      expect(req.requestHeaders.Origin).toBeUndefined();

      const res = applyExtensionResponseHeaders(url, "media", "file:///app", {});
      expect(res.changed).toBe(true);
      expect(res.responseHeaders["Access-Control-Allow-Origin"]).toEqual(["*"]);
      expect(res.responseHeaders["Cross-Origin-Resource-Policy"]).toEqual([
        "cross-origin",
      ]);
    }
  });

  it("rewrites MegaPlay, FlixCloud, AnimeSalt, Ravok getVideo XHR, and AnimeDekho headers", () => {
    const mp = applyExtensionRequestHeaders(
      "https://eclipseharbor.top/playlist.m3u8",
      "xhr",
      undefined,
      {},
    );
    expect(mp.requestHeaders.Referer).toBe("https://megaplay.buzz/");
    expect(mp.requestHeaders.Origin).toBe("https://megaplay.buzz");

    const fc = applyExtensionRequestHeaders(
      "https://vault-94.rundowncdn.top/seg.ts",
      "xhr",
      undefined,
      {},
    );
    expect(fc.requestHeaders.Referer).toBe("https://flixcloud.cc/");

    const ravokVideo = applyExtensionRequestHeaders(
      "https://ravok.buzz/player/index.php?data=abc&do=getVideo",
      "xhr",
      "http://127.0.0.1:48912",
      {},
    );
    expect(ravokVideo.requestHeaders["X-Requested-With"]).toBe("XMLHttpRequest");
    expect(ravokVideo.requestHeaders.Referer).toBe("https://ravok.buzz/");
    expect(ravokVideo.requestHeaders.Origin).toBe("https://ravok.buzz");

    const dekho = resolveExtensionHeadersForUrl(
      "https://animedekho.app/api/ep/1",
    );
    expect(dekho.headers.Referer).toBe("https://animedekho.app/");
    expect(dekho.headers.Cookie).toBe("toronites_server=vidstream");

    const loopback = applyExtensionRequestHeaders(
      "http://127.0.0.1:48912/proxy?url=test",
      "xhr",
      undefined,
      {},
    );
    expect(loopback.changed).toBe(false);
  });
});

describe("MovieBox cryptographic signer & HTML/Packer extractors", () => {
  it("generates canonical x-client-token and x-tr-signature headers", () => {
    const hdrs = movieBoxResolver.buildAuthHeaders(
      "GET",
      "https://api3.aoneroom.com/wefeed-mobile-bff/test?z=2&a=1",
      null,
      "tok_abc",
      "deadbeef01",
    );
    expect(hdrs.authorization).toBe("Bearer tok_abc");
    expect(hdrs["x-device-id"]).toBe("deadbeef01");
    expect(hdrs["x-client-token"]).toMatch(/^\d+,[0-9a-f]{32}$/);
    expect(hdrs["x-tr-signature"]).toMatch(/^\d+\|2\|[A-Za-z0-9+/=]+$/);
  });

  it("parses HTML DOM selectors, siblings, script rawData, and abs URLs", () => {
    const html = `
      <html><head><title>Sample Movie (2025)</title></head><body>
        <article>
          <h5>Episode 3</h5>
          <div><a href="/go/hubcloud/123">HubCloud Download</a></div>
        </article>
        <script>var a = "1 < 2"; var url = 'https://cdn.example/video.m3u8';</script>
      </body></html>`;
    const doc = parseHtml(html, "https://site.example/post/");
    expect(doc.title()).toBe("Sample Movie (2025)");
    const h5 = doc.select("h5").find((e) => /Episode 3/i.test(e.text()));
    expect(h5?.nextElementSibling()?.selectFirst("a[href*='hubcloud']")?.attr("abs:href")).toBe(
      "https://site.example/go/hubcloud/123",
    );
    expect(doc.selectFirst("script")?.data()).toContain("1 < 2");
  });

  it("unpacks Dean Edwards p,a,c,k,e,r script payloads", () => {
    const packed =
      "eval(function(p,a,c,k,e,d){return p}('0 1=\"2://3.4/5.6\";',7,7,'var|file|https|vid|example|master|m3u8'.split('|'),0,{}))";
    const unpacked = unpackDeanEdwards(packed);
    expect(unpacked).toContain('var file="https://vid.example/master.m3u8";');
  });
});

describe("Local Desktop Engine HTTP server & SSRF protection", () => {
  let baseUrl = "";

  it("starts loopback HTTP server and serves /health, /api/movies/servers, and /api/logs", async () => {
    const ok = await localServer.start();
    expect(ok).toBe(true);
    baseUrl = localServer.getBaseUrl();

    const healthRes = await fetch(`${baseUrl}/health`);
    expect(healthRes.status).toBe(200);
    const health = (await healthRes.json()) as {
      ok: boolean;
      service: string;
      version: string;
      capabilities: string[];
    };
    expect(health.ok).toBe(true);
    expect(health.service).toBe("zenkai-helper");
    expect(health.version).toBe(EXTENSION_VERSION);
    expect(health.capabilities).toContain("hdhub4u");
    expect(health.capabilities).toContain("moviebox-direct");
    expect(health.capabilities).toContain("direct-download");

    const srvRes = await fetch(`${baseUrl}/api/movies/servers`);
    const srvData = (await srvRes.json()) as {
      success: boolean;
      servers: Array<{ id: string }>;
    };
    expect(srvData.success).toBe(true);
    expect(srvData.servers.map((s) => s.id)).toEqual([
      "moviebox",
      "hdhub4u",
      "moviesdrive",
      "bollyflix",
      "rogmovies",
    ]);

    const logsRes = await fetch(`${baseUrl}/api/logs`);
    const logsData = (await logsRes.json()) as {
      ok: boolean;
      logs: Array<{ tag: string; message: string }>;
    };
    expect(logsData.ok).toBe(true);
    expect(Array.isArray(logsData.logs)).toBe(true);
  });

  it("blocks private/loopback/metadata targets on /proxy and /api/fetch", async () => {
    for (const target of [
      "http://127.0.0.1:48912/health",
      "http://localhost/etc/passwd",
      "http://169.254.169.254/latest/meta-data",
      "file:///c:/windows/win.ini",
    ]) {
      const r1 = await fetch(`${baseUrl}/proxy?url=${encodeURIComponent(target)}`);
      expect(r1.status).toBe(403);
      const r2 = await fetch(`${baseUrl}/api/fetch?url=${encodeURIComponent(target)}`);
      expect(r2.status).toBe(403);
    }
  });

  it("rewrites M3U8 key URIs and relative segment paths to proxied local URLs", () => {
    const manifest = [
      "#EXTM3U",
      '#EXT-X-KEY:METHOD=AES-128,URI="key.bin"',
      "seg_001.ts",
    ].join("\n");
    const out = rewriteM3u8(
      manifest,
      "https://cdn.example/hls/master.m3u8",
      { Referer: "https://megaplay.buzz/" },
      "http://127.0.0.1:48912",
    );
    expect(out).toContain(
      `URI="${buildProxyUrl("https://cdn.example/hls/key.bin", { Referer: "https://megaplay.buzz/" }, { baseOrigin: "http://127.0.0.1:48912" })}"`,
    );
    expect(out).toContain(
      buildProxyUrl("https://cdn.example/hls/seg_001.ts", { Referer: "https://megaplay.buzz/" }, { baseOrigin: "http://127.0.0.1:48912" }),
    );
  });

  afterAll(async () => {
    await localServer.stop();
  });
});

describe("Renderer provider registry & apiBase desktop routing", () => {
  it("lists all built-in APK-style direct movie/TV providers without regional duplicate or embeds", () => {
    const ids = listProviders("movie").map((p) => p.id);
    expect(ids).toEqual([
      "moviebox",
      "hdhub4u",
      "moviesdrive",
      "bollyflix",
      "rogmovies",
    ]);
    expect(providerUrl("hdhub4u", "tv", 1396, 2, 5)).toBe(
      "/api/movies/stream?id=1396&type=tv&s=2&e=5&server=hdhub4u",
    );
  });

  it("filters out anime-only CS3 plugins and MegaProvider from Movies/TV server list", async () => {
    const fetchMock = vi.fn(async () =>
      new Response(
        JSON.stringify({
          ok: true,
          sources: [
            { serverId: "cs3_megaprovider", name: "MegaProvider", kindLabel: "CS3", supportedCategories: ["Movies", "TV Series"], isCs3: true },
            { serverId: "cs3_anichi", name: "Anichi", kindLabel: "CS3", supportedCategories: ["Movies", "TV Series"], isCs3: true },
            { serverId: "cs3_animedekho", name: "AnimeDekho", kindLabel: "CS3", supportedCategories: ["Anime", "Movies"], isCs3: true },
            { serverId: "cs3_allmovielandprovider", name: "AllMovieLand", kindLabel: "CS3", supportedCategories: ["Movies", "TV Series"], isCs3: true },
          ],
        }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      ),
    );
    vi.stubGlobal("fetch", fetchMock);
    try {
      const providers = await fetchProviders("movie");
      const ids = providers.map((p) => p.id);
      expect(ids).not.toContain("cs3_megaprovider");
      expect(ids).not.toContain("cs3_anichi");
      expect(ids).not.toContain("cs3_animedekho");
      expect(ids).toContain("cs3_allmovielandprovider");
    } finally {
      vi.unstubAllGlobals();
    }
  });

  it("routes relative /api & /proxy calls to window.zenkai.serverUrl on Desktop", async () => {
    const prevWin = (globalThis as Record<string, unknown>).window;
    (globalThis as Record<string, unknown>).window = {
      zenkai: { isDesktop: true, serverUrl: "http://127.0.0.1:48915" },
      location: { protocol: "file:" },
    };
    try {
      vi.resetModules();
      const { apiUrl, getApiBase } = await import(
        "../../src/renderer/src/services/apiBase"
      );
      expect(getApiBase()).toBe("http://127.0.0.1:48915");
      expect(apiUrl("/api/stream?id=21")).toBe(
        "http://127.0.0.1:48915/api/stream?id=21",
      );
      expect(apiUrl("https://cdn.example/a.mp4")).toBe(
        "https://cdn.example/a.mp4",
      );
    } finally {
      if (prevWin === undefined) delete (globalThis as Record<string, unknown>).window;
      else (globalThis as Record<string, unknown>).window = prevWin;
    }
  });

  it("preserves MKV, MP4, WEBM, and TS extensions and validates container signatures", async () => {
    expect(sanitizeDownloadFilename("Inception (2010) [1080p].mkv")).toBe(
      "Inception (2010) [1080p].mkv",
    );
    expect(sanitizeDownloadFilename("Movie [720p].mp4")).toBe("Movie [720p].mp4");
    expect(sanitizeDownloadFilename("Episode 1.ts")).toBe("Episode 1.ts");
    expect(sanitizeDownloadFilename("Clip.webm")).toBe("Clip.webm");
    expect(sanitizeDownloadFilename("Untitled")).toBe("Untitled.mp4");

    const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "zenkai-dl-fmt-"));
    try {
      const mp4 = path.join(tmp, "sample.mp4");
      fs.writeFileSync(mp4, Buffer.from([0, 0, 0, 24, 0x66, 0x74, 0x79, 0x70, 0x69, 0x73, 0x6f, 0x6d]));
      await expect(verifyMediaFileIntegrity(mp4, ".mp4")).resolves.toBeUndefined();

      const mkv = path.join(tmp, "sample.mkv");
      fs.writeFileSync(mkv, Buffer.from([0x1a, 0x45, 0xdf, 0xa3, 0x9f, 0x42, 0x86, 0x81]));
      await expect(verifyMediaFileIntegrity(mkv, ".mkv")).resolves.toBeUndefined();

      const htmlFake = path.join(tmp, "fake.mkv");
      fs.writeFileSync(htmlFake, Buffer.from("<html>403 Forbidden</html>"));
      await expect(verifyMediaFileIntegrity(htmlFake, ".mkv")).rejects.toThrow(/EBML/i);
    } finally {
      fs.rmSync(tmp, { recursive: true, force: true });
    }
  });

  it("verifies live HTTP server stays stopped cleanly on shutdown", async () => {
    const srv = http.createServer();
    expect(srv).toBeDefined();
    expect(localServer.isRunning()).toBe(false);
  });

  it("rewrites FlixCloud wrapper M3U8 relative key.bin against inner upstream URL", () => {
    const manifest = [
      "#EXTM3U",
      '#EXT-X-KEY:METHOD=AES-128,URI="key.bin",IV=0x5d443c18f14e0920aee4d7d5fbcfb51e',
      "#EXTINF:5.25,",
      "https://vault-95.rundowncdn.top/_v7/abc/seg-0.webp",
    ].join("\n");
    const wrapperUrl =
      "https://enc-dec.app/api/parse-flixcloud?url=https%3A%2F%2Ffetch9.flixcloud.cc%2F_v7%2Fabc%2Fvideo.m3u8&w_payload=testpayload";
    const rewritten = rewriteM3u8(
      manifest,
      wrapperUrl,
      { Referer: "https://flixcloud.cc/" },
      "http://127.0.0.1:48913",
    );
    expect(rewritten).toContain(
      encodeURIComponent("https://fetch9.flixcloud.cc/_v7/abc/key.bin"),
    );
    expect(rewritten).not.toContain(encodeURIComponent("https://enc-dec.app/api/key.bin"));
    expect(rewritten).toContain(
      encodeURIComponent("https://vault-95.rundowncdn.top/_v7/abc/seg-0.webp"),
    );
  });

  it("injects MegaPlay Referer on hypernest.fit and distantdaydreams.org CDN rules", () => {
    const segReq = applyExtensionRequestHeaders(
      "https://gnuyz.hypernest.fit/anime/abc/seg-1.jpg",
      "xhr",
      undefined,
      {},
    );
    expect(segReq.changed).toBe(true);
    expect(segReq.requestHeaders.Referer).toBe("https://megaplay.buzz/");

    const subReq = applyExtensionRequestHeaders(
      "https://315nk.distantdaydreams.org/anime/abc/subtitles/eng.vtt",
      "xhr",
      undefined,
      {},
    );
    expect(subReq.changed).toBe(true);
    expect(subReq.requestHeaders.Referer).toBe("https://megaplay.buzz/");
  });

  it("generates base fallback queries and avoids season-mismatch or noise overlap", () => {
    const queries = buildExtensionSearchQueries("Tokyo Revengers Season 2");
    expect(queries[0]).toBe("Tokyo Revengers Season 2");
    expect(queries).toContain("Tokyo Revengers");

    const s2Score = scoreTitleMatch(
      "Tokyo Revengers Season 2",
      "anime",
      2023,
      "Tokyo Revengers Season 2",
      "anime",
      "2023",
      2,
      "dub",
    );
    const arcScore = scoreTitleMatch(
      "Tokyo Revengers: Christmas Showdown",
      "anime",
      2023,
      "Tokyo Revengers Season 2",
      "anime",
      "2023",
      2,
      "dub",
    );
    const wrongSeasonScore = scoreTitleMatch(
      "Tokyo Revengers Season 01 Hindi - Japanese",
      "movie",
      2021,
      "Tokyo Revengers Season 2",
      "anime",
      "2023",
      2,
      "dub",
    );
    const randomShowScore = scoreTitleMatch(
      "Shy Season 2",
      "anime",
      2024,
      "Tokyo Revengers Season 2",
      "anime",
      "2023",
      2,
      "dub",
    );
    expect(s2Score).toBeGreaterThan(arcScore);
    expect(arcScore).toBeGreaterThan(wrongSeasonScore);
    expect(randomShowScore).toBe(-1);
  });

  it("defaults Web portal URLs to env configuration and matches article/plural variants like The Ring & Rings of Power", () => {
    expect(typeof WEB_URL).toBe("string");
    expect(Array.isArray(ALLOWED_ORIGINS)).toBe(true);

    const ringQueries = buildExtensionSearchQueries("The Ring");
    expect(ringQueries).toContain("The Ring");
    expect(ringQueries).toContain("Ring");

    const intoRingScore = scoreTitleMatch(
      "Into the Ring",
      "tv",
      2020,
      "Into the Ring",
      "tv",
      "2020",
      1,
      "sub",
    );
    const ringMovieScore = scoreTitleMatch(
      "The Ring",
      "movie",
      2002,
      "Into the Ring",
      "tv",
      "2020",
      1,
      "sub",
    );
    expect(intoRingScore).toBeGreaterThan(ringMovieScore);

    const ringsOfPowerScore = scoreTitleMatch(
      "The Lord of the Rings: The Rings of Power",
      "tv",
      2022,
      "The Rings of Power",
      "tv",
      "2022",
      1,
      "sub",
    );
    expect(ringsOfPowerScore).toBeGreaterThan(0);
  });

  it("populates TV episodes for built-in tmdb://tv items in loadExtensionDetail", async () => {
    const fetchMock = vi.fn(async (input: string | URL) => {
      const url = String(input);
      if (url.includes("/tv/104735/season/1")) {
        return new Response(
          JSON.stringify({
            episodes: [
              { episode_number: 1, name: "Episode 1", overview: "Intro", runtime: 60 },
              { episode_number: 2, name: "Episode 2", overview: "Next", runtime: 62 },
            ],
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }
      if (url.includes("/tv/104735")) {
        return new Response(
          JSON.stringify({
            name: "Into The Ring",
            first_air_date: "2020-07-01",
            seasons: [{ season_number: 0 }, { season_number: 1 }],
            external_ids: { imdb_id: "tt12392504" },
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }
      return new Response("{}", { status: 404 });
    });
    vi.stubGlobal("fetch", fetchMock);
    vi.stubEnv("TMDB_API_KEY", "test-tmdb-key");
    vi.stubEnv("TMDB_BEARER_TOKEN", "test-tmdb-token");
    try {
      const detail = await loadExtensionDetail(
        "moviebox",
        "tmdb://tv/104735",
        "Into The Ring",
        "tv",
      );
      expect(detail.title).toBe("Into The Ring");
      expect(detail.episodes.length).toBe(2);
      expect(detail.episodes[0].data).toBe("tmdb://tv/104735?s=1&e=1");
      expect(detail.episodes[1].data).toBe("tmdb://tv/104735?s=1&e=2");
      expect(detail.directMovieDataUrl).toBe("tmdb://tv/104735?s=1&e=1");
    } finally {
      vi.unstubAllEnvs();
      vi.unstubAllGlobals();
    }
  });

  it("handles numeric year and curly/square dub tags ({hindi} [eng]) in MovieBox resolver", async () => {
    movieBoxResolver.invalidateToken();
    const fetchMock = vi.fn(async (input: string | URL) => {
      const url = String(input);
      if (url.includes("/tab/ranking-list")) {
        return new Response(JSON.stringify({ code: 0, data: {} }), {
          status: 200,
          headers: {
            "Content-Type": "application/json",
            "x-user": JSON.stringify({ token: "unit_test_mb_token" }),
          },
        });
      }
      if (url.includes("/wefeed-mobile-bff/subject-api/search") || url.includes("/wefeed-h5api-bff/subject/search")) {
        return new Response(
          JSON.stringify({
            code: 0,
            data: {
              items: [
                {
                  subjectId: "mb_orig",
                  title: "Into The Ring",
                  subjectType: 2,
                  releaseDate: "2020-07-01",
                  detailUrl: "/detail/into-the-ring-1",
                },
                {
                  subjectId: "mb_hi_en",
                  title: "Into The Ring (2020) {hindi} [eng]",
                  subjectType: 2,
                  releaseDate: "2020-07-01",
                  detailUrl: "/detail/into-the-ring-hi-2",
                },
              ],
            },
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }
      if (url.includes("/wefeed-mobile-bff/subject-api/get")) {
        return new Response(
          JSON.stringify({
            code: 0,
            data: {
              title: "Into The Ring",
              detailUrl: "/detail/into-the-ring-1",
              dubs: [],
              resourceDetectors: [
                {
                  resolutionList: [
                    {
                      se: 1,
                      ep: 1,
                      resolution: "1080",
                      resourceLink: "https://cdn.example.invalid/into-the-ring-s1e1.mp4",
                      duration: 3600,
                      size: 650_000_000,
                    },
                  ],
                },
              ],
            },
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }
      return new Response("{}", { status: 404 });
    });
    vi.stubGlobal("fetch", fetchMock);
    try {
      const res = await movieBoxResolver.resolveStream({
        tmdbId: 0,
        type: "tv",
        season: 1,
        episode: 1,
        title: "Into The Ring",
        year: 2020,
      });
      expect(res.success).toBe(true);
      expect(res.streams.length).toBeGreaterThan(0);
      expect(res.streams[0].quality).toBe("1080p");
      expect(res.dubs.some((d) => d.id === "mb_hi_en" && d.label === "Hindi + English Dub")).toBe(true);
    } finally {
      vi.unstubAllGlobals();
      movieBoxResolver.invalidateToken();
    }
  });

  it("uses POST /api/extensions/links when episode data exceeds 600 chars", async () => {
    const fetchMock = vi.fn(async () =>
      new Response(JSON.stringify({ success: true, streams: [], subtitles: [] }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      }),
    );
    vi.stubGlobal("fetch", fetchMock);
    try {
      const largePayload = JSON.stringify({ file: "x".repeat(900) });
      await loadExtensionItemLinks({
        source: "cs3_allmovielandprovider",
        data: largePayload,
        type: "tv",
        s: 1,
        e: 1,
        title: "The Rings of Power",
      });
      expect(fetchMock).toHaveBeenCalledTimes(1);
      const [calledUrl, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit];
      expect(calledUrl).toMatch(/\/api\/extensions\/links$/);
      expect(init.method).toBe("POST");
      expect(String(init.body)).toContain("x".repeat(100));
    } finally {
      vi.unstubAllGlobals();
    }
  });

  it("drops triple-slash mkvcinemas fake links and resolves working web CDN Hindi stream", async () => {
    movieBoxResolver.invalidateToken();
    const fetchMock = vi.fn(async (input: string | URL) => {
      const url = String(input);
      if (url.includes("/tab/ranking-list")) {
        return new Response(JSON.stringify({ code: 0, data: {} }), {
          status: 200,
          headers: {
            "Content-Type": "application/json",
            "x-user": JSON.stringify({ token: "unit_test_mb_token_2" }),
          },
        });
      }
      if (url.includes("/wefeed-mobile-bff/subject-api/search")) {
        return new Response(
          JSON.stringify({
            code: 0,
            data: {
              items: [
                {
                  subjectId: "mb_orig_ring",
                  title: "The Ring",
                  subjectType: 1,
                  releaseDate: "2002-10-18",
                  detailUrl: "/detail/the-ring",
                },
                {
                  subjectId: "mb_hindi_ring",
                  title: "The Ring [Hindi]",
                  subjectType: 1,
                  releaseDate: "2002-10-18",
                  detailUrl: "/detail/the-ring-hindi",
                },
              ],
            },
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }
      if (url.includes("/wefeed-mobile-bff/subject-api/get")) {
        return new Response(
          JSON.stringify({
            code: 0,
            data: {
              title: "The Ring [Hindi]",
              detailUrl: "https://movie-box.co/detail/the-ring-hindi",
              dubs: [],
              resourceDetectors: [
                {
                  resourceLink: "https:///mkvcinemas.cat/677e0e96/The Ring-1080P",
                  firstSize: 2516153154,
                  resolutionList: [],
                },
              ],
            },
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }
      if (url.includes("/wefeed-h5api-bff/subject/play")) {
        return new Response(
          JSON.stringify({
            code: 0,
            data: {
              streams: [
                {
                  id: "st_1",
                  format: "MP4",
                  resolutions: "1080",
                  codecName: "h264",
                  duration: 6916,
                  size: 2516153154,
                  url: "https://bcdnxw.hakunaymatata.com/resource/0e1f0e57.mp4?sign=ok",
                },
              ],
            },
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }
      return new Response("{}", { status: 404 });
    });
    vi.stubGlobal("fetch", fetchMock);
    try {
      const res = await movieBoxResolver.resolveStream({
        tmdbId: 0,
        type: "movie",
        title: "The Ring",
        year: 2002,
        dubId: "mb_hindi_ring",
      });
      expect(res.success).toBe(true);
      expect(res.streams).toHaveLength(1);
      expect(res.streams[0].streamUrl).toBe(
        "https://bcdnxw.hakunaymatata.com/resource/0e1f0e57.mp4?sign=ok",
      );
      expect(res.streams[0].streamUrl).not.toContain("mkvcinemas.cat");
    } finally {
      vi.unstubAllGlobals();
      movieBoxResolver.invalidateToken();
    }
  });
});
