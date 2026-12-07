import { describe, expect, it, vi } from "vitest";

describe("Preload built-in Companion v1.3.0 & download bridge", () => {
  it("exposes window.__ZENKAI_COMPANION__, window.zenkai.server, and bridges zenkai:extension-download", async () => {
    vi.resetModules();

    const exposed = new Map<string, unknown>();
    const invoked: Array<{ channel: string; payload: unknown }> = [];
    const docListeners = new Map<string, Array<(e: unknown) => void>>();
    const winListeners = new Map<string, Array<(e: unknown) => void>>();
    const dispatched: Array<{ type: string; detail: unknown }> = [];
    const dataset: Record<string, string> = {};

    const fakeWindow = {
      addEventListener: (ev: string, cb: (e: unknown) => void) => {
        const list = winListeners.get(ev) ?? [];
        list.push(cb);
        winListeners.set(ev, list);
      },
      dispatchEvent: (event: { type: string; detail?: unknown }) => {
        dispatched.push({ type: event.type, detail: event.detail });
        const list = winListeners.get(event.type) ?? [];
        for (const cb of list) cb(event);
        return true;
      },
    };

    const fakeDocument = {
      documentElement: { dataset },
      getElementById: () => null,
      querySelector: () => null,
      addEventListener: (ev: string, cb: (e: unknown) => void) => {
        const list = docListeners.get(ev) ?? [];
        list.push(cb);
        docListeners.set(ev, list);
      },
    };

    const prevWin = (globalThis as Record<string, unknown>).window;
    const prevDoc = (globalThis as Record<string, unknown>).document;
    const prevCustomEvent = (globalThis as Record<string, unknown>).CustomEvent;

    (globalThis as Record<string, unknown>).window = fakeWindow;
    (globalThis as Record<string, unknown>).document = fakeDocument;
    (globalThis as Record<string, unknown>).CustomEvent = class {
      type: string;
      detail: unknown;
      constructor(type: string, init?: { detail?: unknown }) {
        this.type = type;
        this.detail = init?.detail;
      }
    };

    vi.doMock("electron", () => ({
      contextBridge: {
        exposeInMainWorld: (key: string, val: unknown) => {
          exposed.set(key, val);
        },
      },
      ipcRenderer: {
        sendSync: vi.fn((ch: string) =>
          ch === "server:getUrlSync" ? "http://127.0.0.1:48912" : undefined,
        ),
        invoke: vi.fn(async (channel: string, payload: unknown) => {
          invoked.push({ channel, payload });
          return undefined;
        }),
        send: vi.fn(),
        on: vi.fn(),
        off: vi.fn(),
      },
    }));

    try {
      await import("../../src/preload/index");

      expect(exposed.get("isElectron")).toBe(true);
      const companion = exposed.get("__ZENKAI_COMPANION__") as {
        active: boolean;
        version: string;
        capabilities: string[];
        desktop: boolean;
        serverUrl: string;
      };
      expect(companion.active).toBe(true);
      expect(companion.version).toBe("1.3.0");
      expect(companion.desktop).toBe(true);
      expect(companion.serverUrl).toBe("http://127.0.0.1:48912");
      expect(companion.capabilities).toContain("acdn-client");
      expect(companion.capabilities).toContain("direct-download");
      expect(companion.capabilities).toContain("hdhub4u");

      const zenkaiApi = exposed.get("zenkai") as {
        serverUrl: string;
        server: Record<string, unknown>;
      };
      expect(zenkaiApi.serverUrl).toBe("http://127.0.0.1:48912");
      expect(typeof zenkaiApi.server.status).toBe("function");
      expect(typeof zenkaiApi.server.refreshToken).toBe("function");

      expect(dataset.zenkaiCompanion).toBe("true");
      expect(dataset.zenkaiCompanionVersion).toBe("1.3.0");

      fakeWindow.dispatchEvent(new CustomEvent("zenkai:ping-companion"));
      expect(dispatched.some((e) => e.type === "zenkai:companion-pong")).toBe(
        true,
      );

      fakeWindow.dispatchEvent(
        new CustomEvent("zenkai:extension-download", {
          detail: {
            url: "/proxy?url=https%3A%2F%2Fcdn.example%2Ffilm.mp4",
            filename: "Film (2026) [1080p].mp4",
          },
        }),
      );

      await new Promise((r) => setTimeout(r, 20));
      expect(invoked).toHaveLength(1);
      expect(invoked[0].channel).toBe("downloads:start");
      expect(invoked[0].payload).toMatchObject({
        url: "http://127.0.0.1:48912/proxy?url=https%3A%2F%2Fcdn.example%2Ffilm.mp4",
        name: "Film (2026) [1080p].mp4",
      });
      expect(
        dispatched.some(
          (e) =>
            e.type === "zenkai:extension-download-result" &&
            (e.detail as { ok?: boolean })?.ok === true,
        ),
      ).toBe(true);
    } finally {
      vi.doUnmock("electron");
      if (prevWin === undefined) {
        delete (globalThis as Record<string, unknown>).window;
      } else {
        (globalThis as Record<string, unknown>).window = prevWin;
      }
      if (prevDoc === undefined) {
        delete (globalThis as Record<string, unknown>).document;
      } else {
        (globalThis as Record<string, unknown>).document = prevDoc;
      }
      if (prevCustomEvent === undefined) {
        delete (globalThis as Record<string, unknown>).CustomEvent;
      } else {
        (globalThis as Record<string, unknown>).CustomEvent = prevCustomEvent;
      }
    }
  });
});
