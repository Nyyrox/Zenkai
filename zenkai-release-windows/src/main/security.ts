import { app, session, shell } from "electron";
import fs from "node:fs";
import path from "node:path";
import { pathToFileURL } from "node:url";
import { ALLOWED_ORIGINS } from "../shared/config";
import { getActiveRendererPath } from "./renderer-updater";
import {
  applyExtensionRequestHeaders,
  applyExtensionResponseHeaders,
} from "./extension-rules";
import { log } from "./logger";

// §6.4: only these three permissions may be granted (T3 step 3).
const ALLOWED_PERMISSIONS = new Set(["notifications", "fullscreen", "media"]);

// §6.3 CSP — change only after review; never add 'unsafe-eval'.
// Allows loopback (127.0.0.1 / localhost) for the pre-installed Zenkai local server & HLS proxy.
const CSP =
  "default-src 'self'; script-src 'self' 'unsafe-inline' https://www.gstatic.com; " +
  "worker-src 'self' blob:; child-src 'self' blob:; " +
  "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; " +
  "img-src 'self' data: blob: https: http://127.0.0.1:* http://localhost:*; " +
  "media-src 'self' blob: https: http://127.0.0.1:* http://localhost:*; " +
  "connect-src 'self' https: http://127.0.0.1:* http://localhost:* ws://127.0.0.1:* ws://localhost:* blob: data:; " +
  "font-src 'self' data: https://fonts.gstatic.com; " +
  "frame-src 'self' blob: https: http://127.0.0.1:* http://localhost:*; object-src 'none'; base-uri 'none';";

function isAllowedOrigin(url: string): boolean {
  try {
    const parsed = new URL(url);
    if (parsed.protocol === "file:" || parsed.protocol === "data:") return true;
    if (!app.isPackaged && parsed.origin === "http://localhost:5173") return true;
    return (ALLOWED_ORIGINS as readonly string[]).includes(parsed.origin);
  } catch {
    return false;
  }
}

// §6.4: openExternal only for https: (and zenkai:, which routes back to our own
// protocol handler). file:, javascript:, and other schemes are rejected.
function openExternalSafe(url: string): void {
  try {
    const u = new URL(url);
    if (u.protocol !== "https:" && u.protocol !== "zenkai:") {
      console.log(`[security] rejected external scheme: ${u.protocol}`);
      return;
    }
    void shell.openExternal(u.href);
    console.log(`[security] opened external: ${u.origin}`);
  } catch {
    console.log("[security] rejected malformed url");
  }
}

// Embeds must not turn pop-ups into real browser windows/tabs (ad redirects). Only pop-ups
// requested by our own UI (app origin or no referrer) may reach the system browser.
function isAppReferrer(
  referrer: string | { url: string } | undefined,
): boolean {
  const raw = typeof referrer === "string" ? referrer : referrer?.url;
  if (!raw) return true;
  try {
    const u = new URL(raw);
    if (u.protocol === "file:" || u.protocol === "data:") return true;
    return (ALLOWED_ORIGINS as readonly string[]).includes(u.origin);
  } catch {
    return false;
  }
}

export function registerSecurity(): void {
  // Navigation lockdown (§6.4): allowlisted origins load in-app, everything
  // else goes to the system browser and never loads in the app.
  app.on("web-contents-created", (_event, wc) => {
    wc.on("will-navigate", (details) => {
      if (isAllowedOrigin(details.url)) return;
      details.preventDefault();
      openExternalSafe(details.url);
    });

    wc.setWindowOpenHandler((details) => {
      if (isAllowedOrigin(details.url)) return { action: "allow" };
      if (isAppReferrer(details.referrer)) openExternalSafe(details.url);
      return { action: "deny" };
    });
  });

  // Permission lockdown: deny-by-default, three allowed (T3 step 3).
  session.defaultSession.setPermissionRequestHandler(
    (_wc, permission, callback) => {
      const allowed = ALLOWED_PERMISSIONS.has(permission);
      if (!allowed) console.log(`[security] permission denied: ${permission}`);
      callback(allowed);
    },
  );

  // Redirect root file:// asset requests to active renderer directory
  session.defaultSession.webRequest.onBeforeRequest(
    {
      urls: [
        "file:///logo.png",
        "file:///characters/*",
        "file:///frames/*",
        "file:///winter/*",
        "file:///og-image.jpg",
      ],
    },
    (details, callback) => {
      try {
        const u = new URL(details.url);
        const rendererDir = path.dirname(getActiveRendererPath());
        const subPath = u.pathname.replace(/^\/+/, "");
        const localFile = path.join(rendererDir, subPath);
        if (fs.existsSync(localFile)) {
          callback({ redirectURL: pathToFileURL(localFile).href });
          return;
        }
      } catch {}
      callback({});
    },
  );

const API_BARRIER_HOSTS = [
  "anilist.co",
  "api.jikan.moe",
  "kitsu.io",
  "anibridge.eliasbenb.dev",
  "arm.haglund.dev",
  "api.themoviedb.org",
  "api.tmdb.org",
] as const;

  // Built-in Companion header rules + public media API header normalization.
  // Electron webRequest allows only one listener per event per session, so both run here.
  session.defaultSession.webRequest.onBeforeSendHeaders((details, callback) => {
    if (
      details.url.startsWith("data:") ||
      details.url.startsWith("blob:") ||
      details.url.startsWith("file:")
    ) {
      callback({});
      return;
    }

    let requestHeaders = { ...details.requestHeaders };
    let changed = false;

    try {
      const hostname = new URL(details.url).hostname.toLowerCase();
      if (
        API_BARRIER_HOSTS.some(
          (h) => hostname === h || hostname.endsWith("." + h),
        )
      ) {
        requestHeaders["User-Agent"] =
          "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36";
        changed = true;
      }
    } catch {}

    const initiator =
      (details as { initiator?: string }).initiator ?? details.referrer;
    const ext = applyExtensionRequestHeaders(
      details.url,
      details.resourceType,
      initiator,
      requestHeaders,
    );
    if (ext.changed) {
      requestHeaders = ext.requestHeaders;
      changed = true;
      log.security.debug(
        `Applied built-in companion rules [${ext.matchedIds.join(",")}] -> ${details.url}`,
      );
    }

    callback(changed ? { requestHeaders } : {});
  });

  // Detailed network response tracking in terminal
  session.defaultSession.webRequest.onCompleted((details) => {
    if (
      details.url.startsWith("data:") ||
      details.url.startsWith("blob:") ||
      (details.url.startsWith("file:") && !details.url.endsWith(".html"))
    ) {
      return;
    }
    const method = details.method || "GET";
    const status = details.statusCode;
    if (status >= 400) {
      log.net.warn(`${method} ${details.url} -> ${status} ${details.statusLine}`);
    } else {
      log.net.debug(`${method} ${details.url} -> ${status}`);
    }
  });

  session.defaultSession.webRequest.onErrorOccurred((details) => {
    if (details.url.startsWith("data:") || details.url.startsWith("blob:")) return;
    log.net.error(`${details.method} ${details.url} -> ERROR: ${details.error}`);
  });

  // CSP header on app-origin document responses (§6.3), iframe normalization,
  // built-in Companion CORS/CORP injection, and renderer XHR CORS fallback.
  session.defaultSession.webRequest.onHeadersReceived((details, callback) => {
    let headers = { ...details.responseHeaders };
    let changed = false;

    const initiator =
      (details as { initiator?: string }).initiator ?? details.referrer;
    const ext = applyExtensionResponseHeaders(
      details.url,
      details.resourceType,
      initiator,
      headers,
    );
    if (ext.changed) {
      headers = ext.responseHeaders;
      changed = true;
    }

    const isAppOrigin =
      details.url.startsWith("file:") ||
      (!app.isPackaged && details.url.startsWith("http://localhost:5173")) ||
      (ALLOWED_ORIGINS as readonly string[]).some((o) =>
        details.url.startsWith(o),
      );

    if (
      isAppOrigin &&
      (details.resourceType === "mainFrame" ||
        details.resourceType === "subFrame")
    ) {
      for (const key of Object.keys(headers)) {
        if (key.toLowerCase() === "content-security-policy")
          delete headers[key];
      }
      headers["Content-Security-Policy"] = [CSP];
      changed = true;
    }

    // Allow iframes (trailers, embed players) to render without being blocked by X-Frame-Options or frame-ancestors
    if (details.resourceType === "subFrame") {
      for (const key of Object.keys(headers)) {
        const lk = key.toLowerCase();
        if (lk === "x-frame-options") {
          delete headers[key];
          changed = true;
        } else if (lk === "content-security-policy") {
          const modified = headers[key].map((v) =>
            v.replace(/frame-ancestors[^;]+;?/gi, ""),
          );
          if (JSON.stringify(modified) !== JSON.stringify(headers[key])) {
            headers[key] = modified;
            changed = true;
          }
        }
      }
    }

    // Normalize CORS for general renderer API / XHR / fetch requests when extension rules did not already set ACAO.
    // Never overwrite loopback bridge CORS with a dev-only http://localhost:5173 origin when the UI runs on file://.
    const isFetch =
      details.resourceType === "xhr" ||
      (details.resourceType as string) === "fetch";
    if (isFetch && !ext.changed) {
      if (normalizeCorsResponseHeaders(headers, details.url, initiator)) {
        changed = true;
      }
    }

    callback(changed ? { responseHeaders: headers } : {});
  });
}

/**
 * Normalizes CORS headers for renderer XHR/fetch requests while preserving
 * existing Access-Control-Allow-Origin headers on local bridge endpoints.
 */
export function normalizeCorsResponseHeaders(
  headers: Record<string, string[]>,
  url: string,
  initiator?: string,
): boolean {
  const existingAcaoKey = Object.keys(headers).find(
    (k) => k.toLowerCase() === "access-control-allow-origin",
  );
  const isHttpInitiator =
    typeof initiator === "string" && /^https?:\/\//i.test(initiator);
  let allowedOrigin = "*";
  if (isHttpInitiator) {
    try {
      allowedOrigin = new URL(initiator).origin;
    } catch {
      allowedOrigin = "*";
    }
  }

  const isLoopback =
    url.startsWith("http://127.0.0.1:") || url.startsWith("http://localhost:");
  if (isLoopback && existingAcaoKey) {
    return false;
  }

  for (const key of Object.keys(headers)) {
    if (key.toLowerCase().startsWith("access-control-allow-")) {
      delete headers[key];
    }
  }
  headers["Access-Control-Allow-Origin"] = [allowedOrigin];
  if (allowedOrigin !== "*") {
    headers["Access-Control-Allow-Credentials"] = ["true"];
  }
  headers["Access-Control-Allow-Methods"] = [
    "GET, POST, PUT, DELETE, OPTIONS, HEAD, PATCH",
  ];
  headers["Access-Control-Allow-Headers"] = ["*"];
  headers["Access-Control-Expose-Headers"] = ["*"];
  if (isLoopback) {
    headers["Access-Control-Allow-Private-Network"] = ["true"];
  }
  return true;
}
