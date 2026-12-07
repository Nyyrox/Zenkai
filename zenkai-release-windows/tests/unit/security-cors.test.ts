import fs from "node:fs";
import path from "node:path";
import { describe, expect, it, vi } from "vitest";

const state = vi.hoisted(() => ({
  onBeforeRequestHandler: null as null | ((details: unknown, cb: (res: unknown) => void) => void),
  onBeforeSendHeadersHandler: null as null | ((details: unknown, cb: (res: unknown) => void) => void),
  onHeadersReceivedHandler: null as null | ((details: unknown, cb: (res: unknown) => void) => void),
}));

vi.mock("electron", () => ({
  app: {
    isPackaged: false,
    on: vi.fn(),
  },
  session: {
    defaultSession: {
      setPermissionRequestHandler: vi.fn(),
      setPermissionCheckHandler: vi.fn(),
      webRequest: {
        onBeforeRequest: (fn: (details: unknown, cb: (res: unknown) => void) => void) => {
          state.onBeforeRequestHandler = fn;
        },
        onBeforeSendHeaders: (fn: (details: unknown, cb: (res: unknown) => void) => void) => {
          state.onBeforeSendHeadersHandler = fn;
        },
        onCompleted: vi.fn(),
        onErrorOccurred: vi.fn(),
        onHeadersReceived: (fn: (details: unknown, cb: (res: unknown) => void) => void) => {
          state.onHeadersReceivedHandler = fn;
        },
      },
    },
  },
  shell: {
    openExternal: vi.fn(),
  },
}));

import {
  normalizeCorsResponseHeaders,
  registerSecurity,
} from "../../src/main/security";

describe("Desktop CORS & loopback bridge security headers", () => {
  it("preserves loopback Access-Control-Allow-Origin * when UI runs on file:// with app.isPackaged=false", () => {
    registerSecurity();
    expect(state.onHeadersReceivedHandler).toBeTypeOf("function");

    const callback = vi.fn();
    state.onHeadersReceivedHandler!(
      {
        url: "http://127.0.0.1:48912/api/movies/discover/movie?page=1&sort=popularity.desc",
        resourceType: "xhr",
        initiator: "file://",
        responseHeaders: {
          "Content-Type": ["application/json"],
          "Access-Control-Allow-Origin": ["*"],
          "Access-Control-Allow-Private-Network": ["true"],
        },
      },
      callback,
    );

    expect(callback).toHaveBeenCalledWith({});
  });

  it("never injects http://localhost:5173 when file:// calls external or loopback URLs without ACAO", () => {
    const loopbackHeaders: Record<string, string[]> = {
      "Content-Type": ["application/json"],
    };
    const changedLoopback = normalizeCorsResponseHeaders(
      loopbackHeaders,
      "http://127.0.0.1:48912/api/movies/trending/movie/week",
      "file://",
    );
    expect(changedLoopback).toBe(true);
    expect(loopbackHeaders["Access-Control-Allow-Origin"]).toEqual(["*"]);
    expect(loopbackHeaders["Access-Control-Allow-Credentials"]).toBeUndefined();
    expect(loopbackHeaders["Access-Control-Allow-Private-Network"]).toEqual(["true"]);

    const nullOriginHeaders: Record<string, string[]> = {};
    normalizeCorsResponseHeaders(
      nullOriginHeaders,
      "https://api.example.com/api/tmdb/discover/movie",
      "null",
    );
    expect(nullOriginHeaders["Access-Control-Allow-Origin"]).toEqual(["*"]);

    const devHeaders: Record<string, string[]> = {};
    normalizeCorsResponseHeaders(
      devHeaders,
      "https://api.example.com/data",
      "http://localhost:5173/movies",
    );
    expect(devHeaders["Access-Control-Allow-Origin"]).toEqual([
      "http://localhost:5173",
    ]);
    expect(devHeaders["Access-Control-Allow-Credentials"]).toEqual(["true"]);
  });

  it("allows loopback 127.0.0.1/localhost server connections in renderer index.html CSP", () => {
    const html = fs.readFileSync(
      path.resolve(process.cwd(), "src/renderer/index.html"),
      "utf8",
    );
    const meta = html.match(
      /<meta\s+http-equiv="Content-Security-Policy"\s+content="([^"]+)"/i,
    );
    expect(meta).not.toBeNull();
    const csp = meta![1];
    expect(csp).toContain("connect-src 'self' https: http://127.0.0.1:* http://localhost:*");
    expect(csp).toContain("media-src 'self' blob: https: http://127.0.0.1:* http://localhost:*");
    expect(csp).toContain("img-src 'self' data: blob: https: http://127.0.0.1:* http://localhost:*");
    expect(csp).toContain("frame-src 'self' blob: https: http://127.0.0.1:* http://localhost:*");
  });

  it("tmdbFetch resolves from api.tmdb.org even when api.themoviedb.org is sinkholed/times out", async () => {
    const fetchMock = vi.fn(async (input: string | URL) => {
      const url = String(input);
      if (url.startsWith("https://api.tmdb.org/3/")) {
        return new Response(JSON.stringify({ results: [{ id: 27205, title: "Inception" }] }), {
          status: 200,
          headers: { "Content-Type": "application/json" },
        });
      }
      throw new Error("ETIMEDOUT");
    });
    vi.stubGlobal("fetch", fetchMock);
    try {
      // @ts-expect-error server/tmdb.js is an untyped ESM module bundled at build time
      const mod = await import("../../server/tmdb.js");
      const data = await mod.tmdbFetch("discover/movie?page=1", { TMDB_API_KEY: "test-tmdb-key", TMDB_BEARER_TOKEN: "test-tmdb-token" });
      expect(data.results[0].id).toBe(27205);
    } finally {
      vi.unstubAllGlobals();
    }
  });
});
