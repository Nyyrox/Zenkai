/**
 * Declarative request/response header rules ported 1:1 from
 * `Zenkai Stream Companion` (extension/rules.json v1.3.0).
 *
 * Applied both at Electron's `session.defaultSession.webRequest` layer
 * and reused by main-process download/proxy fetchers so all CDN streams,
 * embeds, subtitles, and regional sources work without a separate browser extension.
 */

export type HeaderOperation = "set" | "remove";

export interface HeaderModification {
  readonly header: string;
  readonly operation: HeaderOperation;
  readonly value?: string;
}

export interface RuleCondition {
  readonly urlFilter?: string;
  readonly requestDomains?: readonly string[];
  readonly excludedRequestDomains?: readonly string[];
  readonly initiatorDomains?: readonly string[];
  readonly resourceTypes?: readonly string[];
}

export interface ExtensionRule {
  readonly id: number;
  readonly priority: number;
  readonly requestHeaders?: readonly HeaderModification[];
  readonly responseHeaders?: readonly HeaderModification[];
  readonly condition: RuleCondition;
}

const ALL_MEDIA_TYPES = [
  "main_frame",
  "sub_frame",
  "media",
  "xmlhttprequest",
  "other",
] as const;

const ALL_ASSET_TYPES = [
  "main_frame",
  "sub_frame",
  "media",
  "xmlhttprequest",
  "image",
  "script",
  "stylesheet",
  "other",
] as const;

const EXCLUDED_APP_DOMAINS = [
  "127.0.0.1",
  "localhost",
] as const;

const APP_INITIATOR_DOMAINS = [
  "localhost",
  "127.0.0.1",
] as const;

const CORS_STD_3: readonly HeaderModification[] = [
  { header: "Access-Control-Allow-Origin", operation: "set", value: "*" },
  {
    header: "Access-Control-Allow-Methods",
    operation: "set",
    value: "GET, HEAD, OPTIONS",
  },
  { header: "Access-Control-Allow-Headers", operation: "set", value: "*" },
];

const CORS_STD_4: readonly HeaderModification[] = [
  ...CORS_STD_3,
  {
    header: "Access-Control-Expose-Headers",
    operation: "set",
    value: "Content-Range, Content-Length, Accept-Ranges, Date, Server",
  },
];

const CORS_FULL_5: readonly HeaderModification[] = [
  ...CORS_STD_4,
  {
    header: "Cross-Origin-Resource-Policy",
    operation: "set",
    value: "cross-origin",
  },
];

const CORS_FULL_5_POST: readonly HeaderModification[] = [
  { header: "Access-Control-Allow-Origin", operation: "set", value: "*" },
  {
    header: "Access-Control-Allow-Methods",
    operation: "set",
    value: "GET, HEAD, POST, OPTIONS",
  },
  { header: "Access-Control-Allow-Headers", operation: "set", value: "*" },
  {
    header: "Access-Control-Expose-Headers",
    operation: "set",
    value: "Content-Range, Content-Length, Accept-Ranges, Date, Server",
  },
  {
    header: "Cross-Origin-Resource-Policy",
    operation: "set",
    value: "cross-origin",
  },
];

const MEGAPLAY_REQ: readonly HeaderModification[] = [
  { header: "Referer", operation: "set", value: "https://megaplay.buzz/" },
  { header: "Origin", operation: "set", value: "https://megaplay.buzz" },
];

const FLIXCLOUD_REQ: readonly HeaderModification[] = [
  { header: "Referer", operation: "set", value: "https://flixcloud.cc/" },
  { header: "Origin", operation: "set", value: "https://flixcloud.cc" },
];

const EXOPLAYER_REQ: readonly HeaderModification[] = [
  { header: "User-Agent", operation: "set", value: "ExoPlayerLib/2.19.1" },
  { header: "Referer", operation: "remove" },
  { header: "Origin", operation: "remove" },
];

const MEGAPLAY_URL_FRAGMENTS: ReadonlyArray<{ id: number; filter: string }> = [
  { id: 12, filter: "*eclipseharbor*" },
  { id: 13, filter: "*nexabloom*" },
  { id: 14, filter: "*stellarfrontier*" },
  { id: 15, filter: "*phantomharbor*" },
  { id: 16, filter: "*shadowharbor*" },
  { id: 17, filter: "*hiddenvertex*" },
  { id: 18, filter: "*emeralddrift*" },
  { id: 19, filter: "*shiora*" },
  { id: 20, filter: "*akirax*" },
  { id: 21, filter: "*imgnex*" },
  { id: 32, filter: "*silentforge*" },
  { id: 41, filter: "*hypernest*" },
  { id: 42, filter: "*distantdaydreams*" },
];

const FLIXCLOUD_URL_FRAGMENTS: ReadonlyArray<{ id: number; filter: string }> = [
  { id: 22, filter: "*rundowncdn*" },
  { id: 23, filter: "*atomic4cdn*" },
  { id: 24, filter: "*vividcdn*" },
  { id: 25, filter: "*fallencdn*" },
];

export const EXTENSION_VERSION = "1.3.0" as const;

export const EXTENSION_RULES: readonly ExtensionRule[] = [
  {
    id: 1,
    priority: 2,
    requestHeaders: [
      { header: "Referer", operation: "set", value: "https://123moviesfree.club/" },
      { header: "Origin", operation: "set", value: "https://123moviesfree.club" },
    ],
    responseHeaders: CORS_STD_4,
    condition: {
      urlFilter: "*bcdnxw*",
      resourceTypes: ALL_MEDIA_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 2,
    priority: 1,
    requestHeaders: [
      { header: "Referer", operation: "set", value: "https://123moviesfree.club/" },
      { header: "Origin", operation: "set", value: "https://123moviesfree.club" },
    ],
    responseHeaders: CORS_STD_4,
    condition: {
      urlFilter: "*bcdnxw.hakunaymatata.com*",
      resourceTypes: ALL_MEDIA_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 3,
    priority: 10,
    requestHeaders: EXOPLAYER_REQ,
    responseHeaders: [
      { header: "Access-Control-Allow-Origin", operation: "set", value: "*" },
      {
        header: "Access-Control-Allow-Methods",
        operation: "set",
        value: "GET, HEAD, POST, OPTIONS",
      },
      { header: "Access-Control-Allow-Headers", operation: "set", value: "*" },
      {
        header: "Access-Control-Expose-Headers",
        operation: "set",
        value: "Content-Range, Content-Length, Accept-Ranges",
      },
      {
        header: "Cross-Origin-Resource-Policy",
        operation: "set",
        value: "cross-origin",
      },
    ],
    condition: {
      urlFilter: "*aoneroom.com*",
      resourceTypes: ALL_MEDIA_TYPES,
    },
  },
  {
    id: 4,
    priority: 1,
    requestHeaders: [
      { header: "Referer", operation: "set", value: "https://sflix.film/" },
    ],
    responseHeaders: CORS_STD_3,
    condition: {
      urlFilter: "*sflix.film*",
      resourceTypes: ALL_MEDIA_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 5,
    priority: 1,
    responseHeaders: [
      { header: "Access-Control-Allow-Origin", operation: "set", value: "*" },
      {
        header: "Access-Control-Allow-Methods",
        operation: "set",
        value: "GET, POST, OPTIONS",
      },
      { header: "Access-Control-Allow-Headers", operation: "set", value: "*" },
    ],
    condition: {
      urlFilter: "*inmoviebox.com*",
      resourceTypes: ALL_MEDIA_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 6,
    priority: 1,
    responseHeaders: CORS_STD_3,
    condition: {
      urlFilter: "*123moviesfree.club*",
      resourceTypes: ALL_MEDIA_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 7,
    priority: 10,
    requestHeaders: EXOPLAYER_REQ,
    responseHeaders: CORS_FULL_5,
    condition: {
      urlFilter: "*bcdn.hakunaymatata.com*",
      resourceTypes: ALL_MEDIA_TYPES,
    },
  },
  {
    id: 8,
    priority: 2,
    requestHeaders: MEGAPLAY_REQ,
    responseHeaders: CORS_FULL_5,
    condition: {
      requestDomains: [
        "megaplay.buzz",
        "megap.buzz",
        "nexabloom.top",
        "nexabloom.space",
        "stellarfrontier.top",
        "stellarfrontier.space",
        "phantomharbor.top",
        "phantomharbor.space",
        "shadowharbor.top",
        "shadowharbor.space",
        "hiddenvertex.top",
        "hiddenvertex.space",
        "emeralddrift.top",
        "emeralddrift.space",
        "eclipseharbor.top",
        "eclipseharbor.space",
        "shiora.top",
        "shiora.space",
        "akirax.top",
        "akirax.space",
        "imgnex.top",
        "imgnex.space",
        "silentforge.top",
        "silentforge.space",
        "hypernest.fit",
        "distantdaydreams.org",
        "megacloud.tv",
        "rabbitstream.net",
        "dokicloud.one",
      ],
      resourceTypes: ALL_ASSET_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 9,
    priority: 2,
    requestHeaders: FLIXCLOUD_REQ,
    responseHeaders: CORS_FULL_5,
    condition: {
      requestDomains: [
        "atomic4cdn.com",
        "enc-dec.app",
        "fallencdn.com",
        "flixcloud.cc",
        "rundowncdn.com",
        "rundowncdn.top",
        "vault-90.rundowncdn.top",
        "vault-94.rundowncdn.top",
        "vividcdn.com",
      ],
      resourceTypes: ALL_ASSET_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 10,
    priority: 2,
    requestHeaders: [
      { header: "Referer", operation: "set", value: "https://animesalt.cx/" },
      { header: "Origin", operation: "remove" },
    ],
    responseHeaders: CORS_FULL_5,
    condition: {
      requestDomains: [
        "animesalt.cx",
        "animesalt.ac",
        "animesalt.ro",
        "as-cdn.top",
        "acdn.top",
        "ravok.buzz",
      ],
      resourceTypes: ALL_ASSET_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 11,
    priority: 2,
    requestHeaders: [
      {
        header: "Referer",
        operation: "set",
        value: "https://playeng.animeapps.top/",
      },
    ],
    responseHeaders: CORS_STD_4,
    condition: {
      requestDomains: [
        "playeng.animeapps.top",
        "animeapps.top",
        "krussdomi.com",
        "advancedairesearchlab.com",
      ],
      resourceTypes: ALL_ASSET_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  ...MEGAPLAY_URL_FRAGMENTS.map(
    ({ id, filter }): ExtensionRule => ({
      id,
      priority: 3,
      requestHeaders: MEGAPLAY_REQ,
      responseHeaders: CORS_FULL_5,
      condition: {
        urlFilter: filter,
        resourceTypes: ALL_ASSET_TYPES,
        excludedRequestDomains: EXCLUDED_APP_DOMAINS,
      },
    }),
  ),
  ...FLIXCLOUD_URL_FRAGMENTS.map(
    ({ id, filter }): ExtensionRule => ({
      id,
      priority: 3,
      requestHeaders: FLIXCLOUD_REQ,
      responseHeaders: CORS_FULL_5,
      condition: {
        urlFilter: filter,
        resourceTypes: ALL_ASSET_TYPES,
        excludedRequestDomains: EXCLUDED_APP_DOMAINS,
      },
    }),
  ),
  {
    id: 26,
    priority: 3,
    requestHeaders: FLIXCLOUD_REQ,
    responseHeaders: CORS_FULL_5,
    condition: {
      requestDomains: ["flixcloud.cc"],
      resourceTypes: ALL_ASSET_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 27,
    priority: 3,
    requestHeaders: [
      { header: "Origin", operation: "remove" },
      { header: "Referer", operation: "set", value: "https://ravok.buzz/" },
    ],
    responseHeaders: CORS_FULL_5,
    condition: {
      urlFilter: "*as-cdn*",
      resourceTypes: ALL_ASSET_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 28,
    priority: 3,
    requestHeaders: [
      { header: "Origin", operation: "remove" },
      { header: "Referer", operation: "set", value: "https://ravok.buzz/" },
    ],
    responseHeaders: CORS_FULL_5,
    condition: {
      requestDomains: ["ravok.buzz"],
      resourceTypes: ALL_ASSET_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 29,
    priority: 3,
    requestHeaders: [
      { header: "Origin", operation: "remove" },
      { header: "Referer", operation: "set", value: "https://animesalt.cx/" },
    ],
    responseHeaders: CORS_FULL_5,
    condition: {
      requestDomains: ["acdn.top"],
      resourceTypes: ALL_ASSET_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 30,
    priority: 3,
    requestHeaders: [
      { header: "Referer", operation: "set", value: "https://opensubtitles.org/" },
    ],
    responseHeaders: CORS_FULL_5,
    condition: {
      urlFilter: "*strem.io*",
      resourceTypes: ALL_MEDIA_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 31,
    priority: 3,
    requestHeaders: [
      { header: "Referer", operation: "set", value: "https://opensubtitles.org/" },
    ],
    responseHeaders: CORS_FULL_5,
    condition: {
      urlFilter: "*opensubtitles*",
      resourceTypes: ALL_MEDIA_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 36,
    priority: 4,
    requestHeaders: [
      { header: "Origin", operation: "set", value: "https://ravok.buzz" },
      { header: "Referer", operation: "set", value: "https://ravok.buzz/" },
    ],
    responseHeaders: CORS_FULL_5_POST,
    condition: {
      requestDomains: ["ravok.buzz"],
      urlFilter: "*do=getVideo*",
      initiatorDomains: APP_INITIATOR_DOMAINS,
      resourceTypes: ["xmlhttprequest"],
    },
  },
  {
    id: 37,
    priority: 4,
    requestHeaders: [
      { header: "X-Requested-With", operation: "set", value: "XMLHttpRequest" },
    ],
    responseHeaders: CORS_FULL_5_POST,
    condition: {
      urlFilter: "*do=getVideo*",
      initiatorDomains: APP_INITIATOR_DOMAINS,
      resourceTypes: ["xmlhttprequest"],
    },
  },
  {
    id: 38,
    priority: 3,
    requestHeaders: [
      { header: "Referer", operation: "set", value: "https://animedekho.app/" },
      { header: "Origin", operation: "remove" },
    ],
    responseHeaders: CORS_FULL_5_POST,
    condition: {
      requestDomains: ["animedekho.app"],
      resourceTypes: ALL_ASSET_TYPES,
      excludedRequestDomains: EXCLUDED_APP_DOMAINS,
    },
  },
  {
    id: 39,
    priority: 3,
    requestHeaders: [
      {
        header: "Cookie",
        operation: "set",
        value: "toronites_server=vidstream",
      },
    ],
    condition: {
      requestDomains: ["animedekho.app"],
      resourceTypes: ["xmlhttprequest", "main_frame", "sub_frame"],
    },
  },
  {
    id: 40,
    priority: 1,
    responseHeaders: CORS_FULL_5_POST,
    condition: {
      urlFilter: "*__zk=1*",
      initiatorDomains: APP_INITIATOR_DOMAINS,
      resourceTypes: ["xmlhttprequest"],
    },
  },
];

// Sort ascending by priority so higher priority rules run last and win on header conflicts.
const SORTED_RULES: readonly ExtensionRule[] = [...EXTENSION_RULES].sort(
  (a, b) => a.priority - b.priority || a.id - b.id,
);

const RESOURCE_TYPE_MAP: Record<string, string> = {
  mainframe: "main_frame",
  main_frame: "main_frame",
  subframe: "sub_frame",
  sub_frame: "sub_frame",
  xhr: "xmlhttprequest",
  fetch: "xmlhttprequest",
  xmlhttprequest: "xmlhttprequest",
  media: "media",
  image: "image",
  script: "script",
  stylesheet: "stylesheet",
  other: "other",
};

export function normalizeResourceType(resourceType: string | undefined): string {
  if (!resourceType) return "other";
  return RESOURCE_TYPE_MAP[resourceType.toLowerCase()] ?? resourceType.toLowerCase();
}

function extractHost(url: string): string {
  try {
    return new URL(url).hostname.toLowerCase();
  } catch {
    return "";
  }
}

function domainMatches(hostname: string, list: readonly string[]): boolean {
  if (!hostname) return false;
  return list.some((d) => hostname === d || hostname.endsWith("." + d));
}

function matchUrlFilter(url: string, filter: string): boolean {
  const parts = filter.toLowerCase().split("*").filter(Boolean);
  if (parts.length === 0) return true;
  const hay = url.toLowerCase();
  let cursor = 0;
  for (const part of parts) {
    const idx = hay.indexOf(part, cursor);
    if (idx === -1) return false;
    cursor = idx + part.length;
  }
  return true;
}

function matchesInitiator(
  initiator: string | undefined,
  allowedDomains: readonly string[] | undefined,
): boolean {
  if (!allowedDomains || allowedDomains.length === 0) return true;
  if (!initiator || initiator.startsWith("file:") || initiator === "null") {
    return true;
  }
  const host = extractHost(initiator);
  return domainMatches(host, allowedDomains);
}

export function matchExtensionRules(
  url: string,
  resourceType: string | undefined,
  initiator?: string,
): ExtensionRule[] {
  const host = extractHost(url);
  if (!host && !url.startsWith("http")) return [];
  const normType = normalizeResourceType(resourceType);

  return SORTED_RULES.filter((rule) => {
    const c = rule.condition;
    if (c.resourceTypes && !c.resourceTypes.includes(normType)) return false;
    if (c.excludedRequestDomains && domainMatches(host, c.excludedRequestDomains)) {
      return false;
    }
    if (c.requestDomains && !domainMatches(host, c.requestDomains)) return false;
    if (c.urlFilter && !matchUrlFilter(url, c.urlFilter)) return false;
    if (!matchesInitiator(initiator, c.initiatorDomains)) return false;
    return true;
  });
}

function setCaseInsensitive<T>(
  record: Record<string, T>,
  header: string,
  value: T,
): void {
  const target = header.toLowerCase();
  for (const existing of Object.keys(record)) {
    if (existing.toLowerCase() === target) {
      delete record[existing];
    }
  }
  record[header] = value;
}

function removeCaseInsensitive<T>(
  record: Record<string, T>,
  header: string,
): boolean {
  const target = header.toLowerCase();
  let removed = false;
  for (const existing of Object.keys(record)) {
    if (existing.toLowerCase() === target) {
      delete record[existing];
      removed = true;
    }
  }
  return removed;
}

export function applyExtensionRequestHeaders(
  url: string,
  resourceType: string | undefined,
  initiator: string | undefined,
  incomingHeaders: Record<string, string>,
): { requestHeaders: Record<string, string>; changed: boolean; matchedIds: number[] } {
  const matched = matchExtensionRules(url, resourceType, initiator);
  if (matched.length === 0) {
    return { requestHeaders: incomingHeaders, changed: false, matchedIds: [] };
  }

  const out = { ...incomingHeaders };
  let changed = false;
  const matchedIds: number[] = [];

  for (const rule of matched) {
    matchedIds.push(rule.id);
    if (!rule.requestHeaders) continue;
    for (const mod of rule.requestHeaders) {
      if (mod.operation === "set" && mod.value !== undefined) {
        setCaseInsensitive(out, mod.header, mod.value);
        changed = true;
      } else if (mod.operation === "remove") {
        if (removeCaseInsensitive(out, mod.header)) {
          changed = true;
        }
      }
    }
  }

  return { requestHeaders: out, changed, matchedIds };
}

export function applyExtensionResponseHeaders(
  url: string,
  resourceType: string | undefined,
  initiator: string | undefined,
  incomingHeaders: Record<string, string[]>,
): { responseHeaders: Record<string, string[]>; changed: boolean; matchedIds: number[] } {
  const matched = matchExtensionRules(url, resourceType, initiator);
  if (matched.length === 0) {
    return { responseHeaders: incomingHeaders, changed: false, matchedIds: [] };
  }

  const out = { ...incomingHeaders };
  let changed = false;
  const matchedIds: number[] = [];

  for (const rule of matched) {
    matchedIds.push(rule.id);
    if (!rule.responseHeaders) continue;
    for (const mod of rule.responseHeaders) {
      if (mod.operation === "set" && mod.value !== undefined) {
        setCaseInsensitive(out, mod.header, [mod.value]);
        changed = true;
      } else if (mod.operation === "remove") {
        if (removeCaseInsensitive(out, mod.header)) {
          changed = true;
        }
      }
    }
  }

  return { responseHeaders: out, changed, matchedIds };
}

/**
 * Resolve outbound request headers + optional stripped header names for Node/main
 * fetchers (downloads, proxy, API probes) using the same declarative rule table.
 */
export function resolveExtensionHeadersForUrl(
  url: string,
  initial: Record<string, string> = {},
): { headers: Record<string, string>; removed: Set<string> } {
  const matched = matchExtensionRules(url, "xmlhttprequest", "http://127.0.0.1");
  const out = { ...initial };
  const removed = new Set<string>();

  for (const rule of matched) {
    if (!rule.requestHeaders) continue;
    for (const mod of rule.requestHeaders) {
      if (mod.operation === "set" && mod.value !== undefined) {
        removed.delete(mod.header.toLowerCase());
        setCaseInsensitive(out, mod.header, mod.value);
      } else if (mod.operation === "remove") {
        removed.add(mod.header.toLowerCase());
        removeCaseInsensitive(out, mod.header);
      }
    }
  }

  return { headers: out, removed };
}
