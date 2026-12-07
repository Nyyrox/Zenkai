import fs from "node:fs";
import path from "node:path";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

// Provide minimal browser storage & window globals when running in Node Vitest environment
const localMap = new Map<string, string>();
const sessionMap = new Map<string, string>();

const storageShim = (map: Map<string, string>): Storage => ({
  getItem: (k: string) => map.get(k) ?? null,
  setItem: (k: string, v: string) => {
    map.set(k, String(v));
  },
  removeItem: (k: string) => {
    map.delete(k);
  },
  clear: () => {
    map.clear();
  },
  get length() {
    return map.size;
  },
  key: (i: number) => Array.from(map.keys())[i] ?? null,
});

if (typeof (globalThis as Record<string, unknown>).localStorage === "undefined") {
  (globalThis as Record<string, unknown>).localStorage = storageShim(localMap);
}
if (typeof (globalThis as Record<string, unknown>).sessionStorage === "undefined") {
  (globalThis as Record<string, unknown>).sessionStorage = storageShim(sessionMap);
}
if (typeof (globalThis as Record<string, unknown>).window === "undefined") {
  (globalThis as Record<string, unknown>).window = {
    location: { protocol: "https:", origin: "https://example.com", pathname: "/", hash: "" },
    addEventListener: () => {},
    removeEventListener: () => {},
    dispatchEvent: () => true,
    setTimeout: globalThis.setTimeout.bind(globalThis),
    clearTimeout: globalThis.clearTimeout.bind(globalThis),
    localStorage: (globalThis as Record<string, unknown>).localStorage,
    sessionStorage: (globalThis as Record<string, unknown>).sessionStorage,
  };
}

import { DIRECT, SERVERS, serverById, type EmbedCtx } from "../../src/renderer/src/lib/servers";
import {
  ALLOWED_EMBED_ORIGINS,
  isAllowedEmbedOrigin,
  isSafeEmbedUrl,
} from "../../src/renderer/src/lib/embedGuard";
import { listProviders, providerUrl } from "../../src/renderer/src/lib/providers";
import {
  ascensionCell,
  claimQuestReward,
  clearAscensionCache,
  getAscensionState,
  recordProgressionActivity,
  syncAscensionWithCloud,
  updateProfileRow,
} from "../../src/renderer/src/lib/ascension/ascensionStore";
import { supabase } from "../../src/renderer/src/lib/supabase";
import {
  addToList,
  createCustomList,
  deleteCustomList,
  finishEpisode,
  getHistory,
  getPrefs,
  markProgress,
  removeFromList,
  savePrefs,
  setStatus,
  toggleAnimeInCustomList,
  toggleFavorite,
  touchHistory,
  applyRemote,
} from "../../src/renderer/src/lib/library";
import {
  DEFAULT_MANGA,
  DEFAULT_NOVEL,
  getReading,
  loadPrefs as loadReaderPrefs,
  removeReading,
  savePrefs as saveReaderPrefs,
  saveReading,
} from "../../src/renderer/src/lib/reading";
import { findActiveCue, parseSubtitleText } from "../../src/renderer/src/lib/subtitles";
import { normalizeCatalogueSort } from "../../src/renderer/src/lib/catalogueSort";

// @ts-expect-error JS server module
import { resolveMovieBoxStream } from "../../server/moviebox.js";
// @ts-expect-error JS server module
import { handle as handleApiRequest } from "../../server/handler.js";

const REPO_ROOT = path.resolve(__dirname, "../..");

describe("1. servers.ts — serverById alias normalization & reanime preservation", () => {
  const sampleCtx: EmbedCtx = {
    anilistId: 21,
    malId: 21,
    tmdb: { id: 37854, type: "tv", season: 1 },
    episode: 5,
    audio: "dub",
    isMovie: false,
  };

  it("preserves reanime as an embed server and maps recloud alias to reanime", () => {
    const reanime = serverById("reanime");
    expect(reanime.id).toBe("reanime");
    expect(reanime.kind).toBe("embed");
    expect(reanime.audio).toBe(true);
    expect(reanime.url?.(sampleCtx)).toContain("/api/embed/reanime?id=21&ep=5&audio=dub");

    expect(serverById("recloud").id).toBe("reanime");
    expect(serverById("  RECLOUD ").id).toBe("reanime");
    expect(serverById("REANIME").id).toBe("reanime");
  });

  it("normalizes hd-1 / hd-2 / hd-3 and salt aliases consistently", () => {
    expect(serverById("hd-1").id).toBe("flixcloud");
    expect(serverById("FlixCloud-Backup").id).toBe("flixcloud");
    expect(serverById("hd-2").id).toBe("megaplay");
    expect(serverById("megaplay-v2").id).toBe("megaplay");
    expect(serverById("hd-3").id).toBe("vidstream");
    expect(serverById("vidstream-pro").id).toBe("vidstream");
    expect(serverById("salt").id).toBe("acdn");
    expect(serverById("acdn-multi").id).toBe("acdn");
  });

  it("keeps exact matches for animesalt-1, animesalt-2, and embed variants", () => {
    expect(serverById("animesalt-1").id).toBe("animesalt-1");
    expect(serverById("animesalt-2").id).toBe("animesalt-2");
    expect(serverById("megaplay-ani").id).toBe("megaplay-ani");
    expect(serverById("megaplay-mal").id).toBe("megaplay-mal");
    expect(serverById("unknown-provider-id").id).toBe(SERVERS[0].id);
  });

  it("DIRECT list contains only direct HLS servers and excludes reanime/animesalt", () => {
    const directIds = DIRECT.map((s) => s.id);
    expect(directIds).toEqual(["megaplay", "vidstream", "flixcloud", "acdn"]);
    expect(directIds).not.toContain("reanime");
  });
});

describe("2. embedGuard.ts — new safe origins vs private-IP & protocol blocking", () => {
  const NEW_PARITY_ORIGINS = [
    "https://rozgarlelo.modiplay.xyz/embed/tmdb/movie?id=550",
    "https://vidbolt.xyz/movie/550",
    "https://vidout.pages.dev/movie/tmdb_550",
    "https://vidlink.pro/movie/550",
    "https://player.smashystream.com/movie/550",
    "https://vidsrc.pm/embed/movie/550",
    "https://moviebox.ph/detail/1",
    "https://movieboxonline.net/movies/x",
    "https://sub.vidbolt.xyz/embed/1",
  ];

  it("allows all newly synced parity embed origins and subdomains", () => {
    expect(ALLOWED_EMBED_ORIGINS).toEqual(
      expect.arrayContaining([
        "rozgarlelo.modiplay.xyz",
        "vidbolt.xyz",
        "vidout.pages.dev",
        "vidlink.pro",
        "player.smashystream.com",
        "vidsrc.pm",
        "moviebox.ph",
        "movieboxonline.net",
      ]),
    );
    for (const url of NEW_PARITY_ORIGINS) {
      expect(isAllowedEmbedOrigin(url)).toBe(true);
      expect(isSafeEmbedUrl(url)).toBe(true);
    }
  });

  it("rejects lookalike domain suffixes and non-allowlisted hosts", () => {
    expect(isAllowedEmbedOrigin("https://evilvidbolt.xyz/movie/550")).toBe(false);
    expect(isAllowedEmbedOrigin("https://vidbolt.xyz.evil.com/movie/550")).toBe(false);
    expect(isSafeEmbedUrl("https://smashystream.com/movie/550")).toBe(false); // must match player.smashystream.com
  });

  it("blocks RFC-1918 subnets, loopback, link-local domains, and dangerous schemes", () => {
    const blocked = [
      "http://localhost/embed",
      "http://127.0.0.1:8080/embed",
      "http://0.0.0.0/embed",
      "http://[::1]/embed",
      "http://10.20.30.40/embed",
      "http://192.168.0.10/embed",
      "http://172.16.1.1/embed",
      "http://172.24.0.5/embed",
      "http://172.31.255.1/embed",
      "https://internal.local/embed",
      "https://metadata.internal/embed",
      "javascript:alert(1)",
      "data:text/html,<h1>x</h1>",
      "blob:https://vidbolt.xyz/123",
      "file:///etc/passwd",
    ];
    for (const url of blocked) {
      expect(isSafeEmbedUrl(url)).toBe(false);
    }
  });
});

describe("3. providers.ts — APK-style direct servers & zero Android-APK-only leaks", () => {
  it("lists clean APK-style direct servers without regional duplicate or embeds", () => {
    for (const ct of ["movie", "tv"] as const) {
      const providers = listProviders(ct);
      expect(providers.map((p) => p.id)).toEqual([
        "moviebox",
        "hdhub4u",
        "moviesdrive",
        "bollyflix",
        "rogmovies",
      ]);
      expect(providers[0]?.label).toBe("MovieBox");
    }
  });

  it("builds clean stream URLs for moviebox movie and TV routes", () => {
    expect(providerUrl("moviebox", "movie", 27205, 1, 1)).toBe(
      "/api/movies/stream?id=27205&type=movie",
    );
    expect(providerUrl("moviebox", "tv", 1396, 3, 7)).toBe(
      "/api/movies/stream?id=1396&type=tv&s=3&e=7",
    );
  });

  it("exposes only public metadata fields and leaks zero Android-APK-only identifiers", () => {
    const providersSource = fs.readFileSync(
      path.join(REPO_ROOT, "src/renderer/src/lib/providers.ts"),
      "utf8",
    );
    expect(providersSource).not.toMatch(/\.apk\b|intent:\/\/|android_app|com\.zenkai\.|mobile-only/i);

    for (const ct of ["movie", "tv", "anime"] as const) {
      const list = listProviders(ct);
      expect(list.length).toBeGreaterThan(0);
      for (const item of list) {
        expect(Object.keys(item).sort()).toEqual(["id", "label", "tags"]);
        expect(item.id).not.toMatch(/apk|android/i);
        expect(item.label).not.toMatch(/apk|android/i);
        const built = providerUrl(item.id, ct, 550, 1, 1);
        expect(built).not.toMatch(/apk|android|intent:/i);
      }
    }
  });
});

describe("4. iceServers.ts — STUN/TURN fallback & VITE_TURN_* env overrides", () => {
  afterEach(() => {
    vi.unstubAllEnvs();
    vi.resetModules();
  });

  it("provides Google/Cloudflare STUN and Open Relay TURN fallback by default", async () => {
    vi.stubEnv("VITE_TURN_URLS", "");
    vi.stubEnv("VITE_TURN_USER", "");
    vi.stubEnv("VITE_TURN_PASS", "");
    vi.resetModules();

    const { ICE_SERVERS } = await import("../../src/renderer/src/lib/iceServers");
    expect(ICE_SERVERS.slice(0, 3)).toEqual([
      { urls: "stun:stun.l.google.com:19302" },
      { urls: "stun:stun1.l.google.com:19302" },
      { urls: "stun:stun.cloudflare.com:3478" },
    ]);
    const turn = ICE_SERVERS[3];
    expect(turn.username).toBe("openrelayproject");
    expect(turn.credential).toBe("openrelayproject");
    expect(Array.isArray(turn.urls)).toBe(true);
    expect(turn.urls).toContain("turns:openrelay.metered.ca:443?transport=tcp");
  });

  it("overrides TURN server when VITE_TURN_URLS, VITE_TURN_USER, and VITE_TURN_PASS are set", async () => {
    vi.stubEnv(
      "VITE_TURN_URLS",
      " turn:turn.example.com:80 , turns:turn.example.com:443?transport=tcp , ",
    );
    vi.stubEnv("VITE_TURN_USER", "zenkai-turn-user");
    vi.stubEnv("VITE_TURN_PASS", "zenkai-turn-pass");
    vi.resetModules();

    const { ICE_SERVERS } = await import("../../src/renderer/src/lib/iceServers");
    expect(ICE_SERVERS).toHaveLength(4);
    expect(ICE_SERVERS[3]).toEqual({
      urls: ["turn:turn.example.com:80", "turns:turn.example.com:443?transport=tcp"],
      username: "zenkai-turn-user",
      credential: "zenkai-turn-pass",
    });
  });

  it("falls back to Open Relay if TURN credentials are incomplete", async () => {
    vi.stubEnv("VITE_TURN_URLS", "turn:turn.example.com:80");
    vi.stubEnv("VITE_TURN_USER", "only-user-no-pass");
    vi.stubEnv("VITE_TURN_PASS", "");
    vi.resetModules();

    const { ICE_SERVERS } = await import("../../src/renderer/src/lib/iceServers");
    expect(ICE_SERVERS[3]?.username).toBe("openrelayproject");
  });
});

describe("5. server/moviebox.js & server/handler.js — regional=true / preferRegional & SSRF", () => {
  const originalFetch = globalThis.fetch;

  afterEach(() => {
    globalThis.fetch = originalFetch;
    vi.restoreAllMocks();
  });

  function installMovieBoxFetchStub(opts?: { hindiHasStreams?: boolean }) {
    const hindiHasStreams = opts?.hindiHasStreams ?? true;
    const searchKeywords: string[] = [];

    globalThis.fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = typeof input === "string" ? input : input.toString();

      if (url.includes("/visitor-login")) {
        return new Response(JSON.stringify({ data: { token: "mb-token-123" } }), { status: 200 });
      }

      if (url.includes("/subject-api/search/v2")) {
        const body = init?.body ? JSON.parse(String(init.body)) : {};
        const kw = String(body.keyword || "");
        searchKeywords.push(kw);

        if (kw === "Dune") {
          return new Response(
            JSON.stringify({
              data: {
                results: [
                  {
                    subjects: [
                      {
                        subjectId: "100",
                        title: "Dune",
                        subjectType: 1,
                        releaseDate: "2021-10-22",
                        detailUrl: "https://moviebox.ph/movies/dune-2021",
                      },
                    ],
                  },
                ],
              },
            }),
            { status: 200 },
          );
        }
        if (kw === "Dune Hindi") {
          return new Response(
            JSON.stringify({
              data: {
                results: [
                  {
                    subjects: [
                      {
                        subjectId: "101",
                        title: "Dune [Hindi]",
                        subjectType: 1,
                        releaseDate: "2021-10-22",
                        detailUrl: "https://moviebox.ph/movies/dune-hindi-2021",
                      },
                    ],
                  },
                ],
              },
            }),
            { status: 200 },
          );
        }
        return new Response(JSON.stringify({ data: { results: [] } }), { status: 200 });
      }

      if (url.includes("/subject-api/get?subjectId=100")) {
        return new Response(
          JSON.stringify({
            data: {
              subjectId: "100",
              title: "Dune",
              detailUrl: "https://moviebox.ph/movies/dune-2021",
              resourceDetectors: [
                {
                  source: "Main",
                  resolutionList: [
                    {
                      resolution: "1080",
                      resourceLink: "https://cdn.example.com/dune-en-1080.mp4",
                      duration: 7200,
                      size: 1024 * 1024 * 900,
                    },
                  ],
                },
              ],
              dubs: [
                { subjectId: "102", lanName: "Tamil", language: "ta" },
              ],
            },
          }),
          { status: 200 },
        );
      }

      if (url.includes("/subject-api/get?subjectId=102")) {
        return new Response(
          JSON.stringify({
            data: {
              subjectId: "102",
              title: "Dune (Tamil)",
              detailUrl: "https://moviebox.ph/movies/dune-tamil-2021",
              resourceDetectors: hindiHasStreams
                ? [
                    {
                      source: "TamilCDN",
                      resolutionList: [
                        {
                          resolution: "1080",
                          resourceLink: "https://cdn.example.com/dune-ta-1080.mp4",
                          duration: 7200,
                          size: 1024 * 1024 * 850,
                        },
                      ],
                    },
                  ]
                : [],
              dubs: [],
            },
          }),
          { status: 200 },
        );
      }

      if (url.includes("/subject-api/get?subjectId=101")) {
        return new Response(
          JSON.stringify({
            data: {
              subjectId: "101",
              title: "Dune [Hindi]",
              detailUrl: "https://moviebox.ph/movies/dune-hindi-2021",
              resourceDetectors: hindiHasStreams
                ? [
                    {
                      source: "HindiCDN",
                      resolutionList: [
                        {
                          resolution: "1080",
                          resourceLink: "https://cdn.example.com/dune-hi-1080.mp4",
                          duration: 7200,
                          size: 1024 * 1024 * 860,
                        },
                      ],
                    },
                  ]
                : [],
              dubs: [],
            },
          }),
          { status: 200 },
        );
      }

      // OpenSubtitles or Web CDN fallback -> empty
      return new Response(JSON.stringify({ subtitles: [], data: { streams: [] } }), { status: 200 });
    }) as typeof fetch;

    return { searchKeywords };
  }

  it("resolveMovieBoxStream queries Hindi/Tamil/Telugu suffixes and auto-selects regional dub when preferRegional=true", async () => {
    const { searchKeywords } = installMovieBoxFetchStub({ hindiHasStreams: true });

    const defaultRes = await resolveMovieBoxStream({
      tmdbId: 438631,
      type: "movie",
      title: "Dune",
      year: "2021",
      preferRegional: false,
    });

    expect(searchKeywords).toEqual(
      expect.arrayContaining(["Dune", "Dune Hindi", "Dune Tamil", "Dune Telugu"]),
    );
    expect(defaultRes.subjectId).toBe("100");
    expect(defaultRes.rawStreamUrl).toBe("https://cdn.example.com/dune-en-1080.mp4");
    expect(defaultRes.dubs.find((d: { id: string; selected: boolean }) => d.id === "100")?.selected).toBe(true);

    const regionalRes = await resolveMovieBoxStream({
      tmdbId: 438631,
      type: "movie",
      title: "Dune",
      year: "2021",
      preferRegional: true,
    });

    // Regional auto-select picks the Indian/regional dub (Tamil from details.dubs or Hindi from sibling search)
    expect(["101", "102"]).toContain(regionalRes.subjectId);
    expect(regionalRes.rawStreamUrl).not.toBe("https://cdn.example.com/dune-en-1080.mp4");
    expect(regionalRes.dubs.find((d: { id: string; selected: boolean }) => d.id === regionalRes.subjectId)?.selected).toBe(true);
  });

  it("falls back gracefully to primary stream when selected regional dub has no streams", async () => {
    installMovieBoxFetchStub({ hindiHasStreams: false });

    const res = await resolveMovieBoxStream({
      tmdbId: 438631,
      type: "movie",
      title: "Dune",
      year: "2021",
      preferRegional: true,
    });

    expect(res.success).toBe(true);
    expect(res.subjectId).toBe("100");
    expect(res.rawStreamUrl).toBe("https://cdn.example.com/dune-en-1080.mp4");
  });

  it("server/handler.js forwards regional=true and separates cache keys from default stream", async () => {
    installMovieBoxFetchStub({ hindiHasStreams: true });

    const reqHeaders = { Origin: "https://example.com", Referer: "https://example.com/" };
    const defaultResp = await handleApiRequest(
      new Request("https://example.com/api/movies/stream?id=777001&type=movie&title=Dune&year=2021", {
        headers: reqHeaders,
      }),
      {},
    );
    expect(defaultResp.status).toBe(200);
    const defaultJson = await defaultResp.json();
    expect(defaultJson.success).toBe(true);
    expect(defaultJson.subjectId).toBe("100");

    const regionalResp = await handleApiRequest(
      new Request("https://example.com/api/movies/stream?id=777001&type=movie&title=Dune&year=2021&regional=true", {
        headers: reqHeaders,
      }),
      {},
    );
    expect(regionalResp.status).toBe(200);
    const regionalJson = await regionalResp.json();
    expect(regionalJson.success).toBe(true);
    expect(["101", "102"]).toContain(regionalJson.subjectId);
  });

  it("server/handler.js /proxy preserves strict SSRF blocking for private IPs, metadata, and file://", async () => {
    const blockedTargets = [
      "http://127.0.0.1:8080/secret",
      "http://localhost/admin",
      "http://169.254.169.254/latest/meta-data/",
      "http://10.0.0.1/internal",
      "http://192.168.1.50/router",
      "http://172.16.0.5/cluster",
      "http://[::1]/loopback",
      "http://user:pass@megaplay.buzz/stream.m3u8",
      "file:///etc/passwd",
    ];

    for (const target of blockedTargets) {
      const res = await handleApiRequest(
        new Request(`https://example.com/proxy?url=${encodeURIComponent(target)}`),
        {},
      );
      expect(res.status).toBe(403);
      const body = await res.json();
      expect(body.error).toBeTruthy();
    }
  });
});

describe("6. ascensionStore.ts — user_quests, add_watchlist & watch_party hooks", () => {
  beforeEach(() => {
    localMap.clear();
    sessionMap.clear();
    clearAscensionCache();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("add_watchlist advances daily_watchlist quest and awards quest + activity XP", async () => {
    const startXp = getAscensionState().totalXp;
    const res = await recordProgressionActivity({
      action: "add_watchlist",
      xp: 10,
      refId: "anime_101",
    });

    expect(res.success).toBe(true);
    // +10 activity XP + 15 daily_watchlist quest auto-claim = 25 XP
    expect(res.xpAwarded).toBe(25);
    const state = getAscensionState();
    expect(state.totalXp).toBe(startXp + 25);
    expect(state.quests["daily_watchlist"]?.completed).toBe(true);
    expect(state.quests["daily_watchlist"]?.claimed).toBe(true);
    expect(state.quests["weekly_quests_10"]?.progress).toBe(1);
  });

  it("watch_party advances daily_party and weekly_party_3 across sessions", async () => {
    const r1 = await recordProgressionActivity({
      action: "watch_party",
      xp: 20,
      refId: "room_1",
    });
    expect(r1.success).toBe(true);
    // +20 activity + 35 daily_party auto-claim = 55 XP
    expect(r1.xpAwarded).toBe(55);
    expect(getAscensionState().quests["daily_party"]?.completed).toBe(true);
    expect(getAscensionState().quests["weekly_party_3"]?.progress).toBe(1);
    expect(getAscensionState().quests["weekly_party_3"]?.completed).toBe(false);

    // Duplicate refId must be idempotent
    const dup = await recordProgressionActivity({
      action: "watch_party",
      xp: 20,
      refId: "room_1",
    });
    expect(dup.success).toBe(false);

    await recordProgressionActivity({ action: "watch_party", xp: 20, refId: "room_2" });
    const r3 = await recordProgressionActivity({ action: "watch_party", xp: 20, refId: "room_3" });
    expect(r3.success).toBe(true);
    // 3rd party session completes weekly_party_3 (+120 XP)
    expect(r3.xpAwarded).toBe(140);
    expect(getAscensionState().quests["weekly_party_3"]?.completed).toBe(true);
    expect(getAscensionState().quests["weekly_party_3"]?.claimed).toBe(true);
  });

  it("syncAscensionWithCloud merges user_quests monotonically without losing local progress", async () => {
    const d = new Date();
    const today = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;

    // Pre-seed local state for the same user with higher local progress on weekly_watch_10
    ascensionCell.set({
      ...getAscensionState(),
      userId: "user-abc",
      quests: {
        ...getAscensionState().quests,
        weekly_watch_10: {
          questId: "weekly_watch_10",
          progress: 6,
          target: 10,
          completed: false,
          claimed: false,
          periodKey: "2026-W49",
        },
      },
    });

    const fromSpy = vi.spyOn(supabase, "from").mockImplementation(((table: string) => {
      if (table === "profiles") {
        return {
          select: () => ({
            eq: () => ({
              maybeSingle: async () => ({
                data: {
                  id: "user-abc",
                  total_xp: 250,
                  login_streak: 3,
                  last_login_date: today,
                  equipped_title: "Otaku",
                  equipped_text_effect: "none",
                  name_color: "default",
                  equipped_frame: null,
                },
                error: null,
              }),
            }),
          }),
          update: () => ({
            eq: async () => ({ data: null, error: null }),
          }),
        };
      }
      if (table === "user_quests") {
        return {
          select: () => ({
            eq: () => ({
              or: async () => ({
                data: [
                  {
                    quest_id: "daily_watchlist",
                    progress: 1,
                    target: 1,
                    completed: true,
                    claimed: true,
                    period_key: today,
                  },
                  {
                    quest_id: "weekly_watch_10",
                    progress: 3,
                    target: 10,
                    completed: false,
                    claimed: false,
                    period_key: "2026-W49",
                  },
                ],
                error: null,
              }),
            }),
          }),
        };
      }
      return {
        upsert: async () => ({ data: null, error: null }),
      };
    }) as unknown as typeof supabase.from);

    vi.spyOn(supabase.auth, "getSession").mockResolvedValue({
      data: { session: null },
      error: null,
    } as never);

    await syncAscensionWithCloud("user-abc", true);

    expect(fromSpy).toHaveBeenCalledWith("user_quests");
    const synced = getAscensionState();
    expect(synced.totalXp).toBe(250);
    expect(synced.quests["daily_watchlist"]?.completed).toBe(true);
    expect(synced.quests["daily_watchlist"]?.claimed).toBe(true);
    // Local progress 6 > cloud 3 is preserved
    expect(synced.quests["weekly_watch_10"]?.progress).toBe(6);
  });

  it("claimQuestReward pushes claim_user_quest RPC when authenticated", async () => {
    const state = getAscensionState();
    ascensionCell.set({
      ...state,
      quests: {
        ...state.quests,
        daily_watch: {
          ...state.quests["daily_watch"],
          progress: 1,
          completed: true,
          claimed: false,
        },
      },
    });

    vi.spyOn(supabase.auth, "getSession").mockResolvedValue({
      data: { session: { user: { id: "user-rpc-1" } } },
      error: null,
    } as never);
    const rpcSpy = vi.spyOn(supabase, "rpc").mockResolvedValue({ data: null, error: null } as never);
    vi.spyOn(supabase, "from").mockImplementation((() => ({
      update: () => ({ eq: async () => ({ data: null, error: null }) }),
    })) as unknown as typeof supabase.from);

    const ok = await claimQuestReward("daily_watch");
    expect(ok).toBe(true);
    expect(rpcSpy).toHaveBeenCalledWith(
      "claim_user_quest",
      expect.objectContaining({
        p_quest_id: "daily_watch",
        p_xp_reward: 25,
        p_quest_type: "daily",
      }),
    );
  });

  it("updateProfileRow caches missing equipped_font_style schema error per session and retries", async () => {
    const payloads: Array<Record<string, unknown>> = [];
    vi.spyOn(supabase, "from").mockImplementation((() => ({
      update: (payload: Record<string, unknown>) => {
        payloads.push(payload);
        return {
          eq: async () =>
            "equipped_font_style" in payload
              ? { data: null, error: { message: "Could not find the 'equipped_font_style' column", code: "PGRST204" } }
              : { data: null, error: null },
        };
      },
    })) as unknown as typeof supabase.from);

    const first = await updateProfileRow("u1", { total_xp: 10 }, "unbounded");
    expect(first.error).toBeNull();
    expect(payloads).toHaveLength(2);
    expect(payloads[0]).toHaveProperty("equipped_font_style", "unbounded");
    expect(payloads[1]).not.toHaveProperty("equipped_font_style");
    expect(sessionMap.get("zk:no_font_col")).toBe("1");

    // Second call skips equipped_font_style immediately
    await updateProfileRow("u1", { total_xp: 20 }, "unbounded");
    expect(payloads).toHaveLength(3);
    expect(payloads[2]).not.toHaveProperty("equipped_font_style");
  });
});

describe("7. Audio / Subtitle / Reading Progress / Watchlist / Sort State Logic", () => {
  beforeEach(() => {
    localMap.clear();
    sessionMap.clear();
    clearAscensionCache();
  });

  const sampleAnime = {
    id: 5001,
    title: "Frieren",
    image: "https://img.example/frieren.jpg",
    color: "#38bdf8",
    score: 91,
    format: "TV",
    episodes: 28,
    year: 2023,
  };

  it("library.ts audio & server prefs sanitize non-direct servers and persist sub/dub", () => {
    savePrefs({ server: "megaplay-ani", audio: "dub" });
    expect(getPrefs()).toEqual({ server: "megaplay", audio: "dub" });

    savePrefs({ server: "flixcloud", audio: "sub" });
    expect(getPrefs()).toEqual({ server: "flixcloud", audio: "sub" });
  });

  it("library.ts touchHistory, finishEpisode, watchlist & custom lists maintain consistent state", () => {
    touchHistory(sampleAnime, { ep: 3, server: "megaplay", audio: "sub", pos: 600, dur: 1400 });
    expect(getHistory(5001)?.ep).toBe(3);
    expect(getHistory(5001)?.pos).toBe(600);

    // Moving to episode 4 resets position to 0
    touchHistory(sampleAnime, { ep: 4, server: "megaplay", audio: "dub" });
    expect(getHistory(5001)?.ep).toBe(4);
    expect(getHistory(5001)?.pos).toBe(0);
    expect(getHistory(5001)?.audio).toBe("dub");

    // Completing final episode marks watchlist item completed
    markProgress(sampleAnime, 28, true);
    finishEpisode({ ...sampleAnime, episodes: 4 }, 4, false);

    // Watchlist & custom list operations
    const secondAnime = { ...sampleAnime, id: 5002, title: "Dandadan", episodes: 12 };
    addToList(secondAnime, "planning");
    setStatus(5002, "watching");
    toggleFavorite(5002);
    const cl = createCustomList("Top Fall");
    toggleAnimeInCustomList(5002, cl.id);

    const listData = JSON.parse(localMap.get("zk:list") || "[]");
    const entry5002 = listData.find((i: { id: number }) => i.id === 5002);
    expect(entry5002.status).toBe("watching");
    expect(entry5002.favorite).toBe(true);
    expect(entry5002.customLists).toEqual([cl.id]);

    deleteCustomList(cl.id);
    const afterDel = JSON.parse(localMap.get("zk:list") || "[]").find((i: { id: number }) => i.id === 5002);
    expect(afterDel.customLists).toEqual([]);

    // AniList remote merge queues watching next episode and drops dropped entries
    applyRemote(
      [
        {
          meta: { ...secondAnime, id: 5003, title: "Bleach" },
          status: "watching",
          progress: 5,
          updated: Date.now() - 5000,
        },
      ],
      "megaplay",
      "sub",
    );
    expect(getHistory(5003)?.ep).toBe(6);

    removeFromList(5002);
    expect(JSON.parse(localMap.get("zk:list") || "[]").some((i: { id: number }) => i.id === 5002)).toBe(false);
  });

  it("subtitles.ts parses SRT, WebVTT, and ASS formats and resolves cues with timing offset", () => {
    const srt = "1\n00:00:01,000 --> 00:00:03,500\n<i>Hello</i>&nbsp;World\n\n2\n00:00:05,000 --> 00:00:07,000\nSecond line";
    const srtCues = parseSubtitleText(srt);
    expect(srtCues).toEqual([
      { start: 1, end: 3.5, text: "Hello World" },
      { start: 5, end: 7, text: "Second line" },
    ]);
    expect(findActiveCue(srtCues, 2.0)).toBe("Hello World");
    expect(findActiveCue(srtCues, 4.0, 1.5)).toBe("Second line");
    expect(findActiveCue(srtCues, 4.0)).toBeNull();

    const vtt = "WEBVTT\n\n00:02.000 --> 00:04.000 align:middle\n{\\an8}Top Cue";
    expect(parseSubtitleText(vtt)).toEqual([{ start: 2, end: 4, text: "Top Cue" }]);

    const ass =
      "[Events]\nDialogue: 0,0:01:10.00,0:01:13.50,Default,,0,0,0,,{\\pos(100,200)}Line 1\\NLine 2";
    expect(parseSubtitleText(ass)).toEqual([{ start: 70, end: 73.5, text: "Line 1\nLine 2" }]);
  });

  it("reading.ts tracks reading progress, awards XP at >=85%, and persists reader prefs", async () => {
    saveReading({
      kind: "manga",
      id: "berserk-1",
      title: "Berserk",
      cover: "https://img.example/b.jpg",
      href: "#/manga/berserk-1",
      resume: "#/manga/berserk-1/read/1",
      label: "Chapter 1",
      progress: 0.4,
    });
    expect(getReading("manga", "berserk-1")?.progress).toBe(0.4);
    expect(getAscensionState().totalXp).toBe(0);

    saveReading({
      kind: "manga",
      id: "berserk-1",
      title: "Berserk",
      cover: "https://img.example/b.jpg",
      href: "#/manga/berserk-1",
      resume: "#/manga/berserk-1/read/1",
      label: "Chapter 1",
      progress: 0.9,
    });
    // Wait a microtask for async progression activity recording
    await Promise.resolve();
    expect(getAscensionState().totalXp).toBeGreaterThanOrEqual(15);

    removeReading("manga", "berserk-1");
    expect(getReading("manga", "berserk-1")).toBeUndefined();

    saveReaderPrefs("zk:novel:prefs", { ...DEFAULT_NOVEL, theme: "sepia", size: 22 });
    expect(loadReaderPrefs("zk:novel:prefs", DEFAULT_NOVEL)).toMatchObject({
      theme: "sepia",
      size: 22,
      font: "serif",
    });
    expect(loadReaderPrefs("zk:missing:prefs", DEFAULT_MANGA)).toEqual(DEFAULT_MANGA);
  });

  it("catalogueSort.ts normalizes sorts and rejects prototype-pollution keys", () => {
    expect(normalizeCatalogueSort(undefined)).toEqual({ valid: true, sort: "popularity" });
    expect(normalizeCatalogueSort("SCORE_DESC")).toEqual({ valid: true, sort: "score" });
    expect(normalizeCatalogueSort("START_DATE_DESC")).toEqual({ valid: true, sort: "newest" });
    expect(normalizeCatalogueSort("TRENDING_DESC").valid).toBe(false);
    expect(normalizeCatalogueSort("__proto__").valid).toBe(false);
    expect(normalizeCatalogueSort("constructor").valid).toBe(false);
    expect(normalizeCatalogueSort("prototype").valid).toBe(false);
  });
});
