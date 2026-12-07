import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import {
  buildGitHubMirrorCandidates,
  cs3Runtime,
  downloadFileWithMirrors,
  inspectCs3Buffer,
  inspectCs3File,
} from "./cs3-runtime";
import { logBuffer } from "./log-buffer";
import { CHROME_UA } from "./types";

export type ExtensionKind =
  | "cs3_plugin"
  | "stremio_addon"
  | "js_video_provider"
  | "js_manga_plugin"
  | "js_novel_plugin";

export interface PluginRepoSource {
  id: string;
  name: string;
  url: string;
  kind: "cs_plugins" | "csx_urls" | "stremio_addon" | "auto";
  isBuiltin: boolean;
  lastSyncedAtMs: number;
  discoveredCount: number;
  lastError?: string;
}

export interface CuratedRepoRecommendation {
  id: string;
  name: string;
  description: string;
  url: string;
  kind: "cs_repo" | "stremio_addon";
  shortcode: string;
  languages: string[];
  categories: string[];
  badge: string;
}

export interface ExternalRepoPluginEntry {
  name: string;
  internalName: string;
  version: string;
  description: string;
  authors: string[];
  status: number;
  downloadUrl: string;
  iconUrl: string;
  repoName: string;
  repoUrl: string;
  pluginKind: ExtensionKind;
  lang: string;
  tvTypes: string[];
  fileSizeBytes: number;
  repositoryUrl: string;
}

export interface StremioCatalogMeta {
  id: string;
  type: string;
  name: string;
  supportsSearch: boolean;
}

export interface InstalledExtensionPlugin {
  id: string;
  serverId: string;
  name: string;
  kind: ExtensionKind;
  version: string;
  manifestUrl: string;
  sourceUrl: string;
  pluginFilePath: string;
  entryClassName: string;
  iconUrl: string;
  author: string;
  description: string;
  types: string[];
  idPrefixes: string[];
  enabled: boolean;
  repoUrl: string;
  lang: string;
  fileSizeBytes: number;
  stremioCatalogs?: StremioCatalogMeta[];
  cs3LoadError?: string;
}

export const CURATED_REPOS_CATALOG: CuratedRepoRecommendation[] = [
  {
    id: "curated_csx",
    name: "CSX (SaurabhKaperwan) Repo",
    description:
      "Hindi dual-audio & 4K HDR Bollywood/Hollywood CloudStream .cs3 plugins (Bollyflix, MoviesDrive, CineStream, VegaMovies).",
    url: "https://cdn.jsdelivr.net/gh/SaurabhKaperwan/CSX@builds/plugins.json",
    kind: "cs_repo",
    shortcode: "csx",
    languages: ["hi", "en"],
    categories: ["Movies", "TV Series", "Anime"],
    badge: "Hindi + 4K",
  },
  {
    id: "curated_phisher",
    name: "Phisher98 Extensions Repo",
    description:
      "Large multi-language CloudStream hub with Anime, Hindi/Regional dubs, Live TV & HD streaming providers.",
    url: "https://cdn.jsdelivr.net/gh/phisher98/cloudstream-extensions-phisher@builds/plugins.json",
    kind: "cs_repo",
    shortcode: "phisher",
    languages: ["en", "hi", "ja", "ko", "ta", "te", "ml", "all"],
    categories: ["Anime", "Movies", "TV Series", "Live TV"],
    badge: "Most Popular",
  },
  {
    id: "curated_megarepo",
    name: "MegaRepo Community Pack",
    description:
      "Multi-repo community loader aggregating repositories across English, Anime, Asian Drama, European & Arabic sources.",
    url: "https://cdn.jsdelivr.net/gh/self-similarity/MegaRepo@builds/repo.json",
    kind: "cs_repo",
    shortcode: "megarepo",
    languages: ["en", "ja", "es", "fr", "de", "ar", "all"],
    categories: ["Anime", "Movies", "TV Series", "Live TV"],
    badge: "All-in-One",
  },
  {
    id: "curated_plavio",
    name: "PlavioHD Multi-Language",
    description: "International bundle covering English, Spanish, French, German, Portuguese, and Anime.",
    url: "https://cdn.jsdelivr.net/gh/kotlinsyd/plaviohd@builds/repo.json",
    kind: "cs_repo",
    shortcode: "plavio",
    languages: ["en", "es", "fr", "de", "pt", "all"],
    categories: ["Anime", "Movies", "TV Series"],
    badge: "Multilingual",
  },
  {
    id: "curated_official_cs",
    name: "Official CloudStream Core",
    description: "Lightweight base tools & open video resolvers.",
    url: "https://cdn.jsdelivr.net/gh/recloudstream/extensions@master/repo.json",
    kind: "cs_repo",
    shortcode: "cspr",
    languages: ["en", "all"],
    categories: ["Movies", "Live TV"],
    badge: "Verified Core",
  },
  {
    id: "curated_torrentio",
    name: "Torrentio (Stremio Addon)",
    description: "Stremio addon for Movies, Series, and Anime metadata/stream indexing.",
    url: "https://torrentio.strem.fun/manifest.json",
    kind: "stremio_addon",
    shortcode: "torrentio",
    languages: ["en", "hi", "ja", "all"],
    categories: ["Torrents", "Movies", "TV Series", "Anime"],
    badge: "Stremio",
  },
  {
    id: "curated_mediafusion",
    name: "MediaFusion Universal",
    description: "Multi-language Stremio addon combining Live TV/Sports, Indian/Global movies & torrents.",
    url: "https://mediafusion.elfhosted.com/manifest.json",
    kind: "stremio_addon",
    shortcode: "mediafusion",
    languages: ["en", "hi", "ta", "te", "ml", "all"],
    categories: ["Live TV", "Torrents", "Movies", "TV Series"],
    badge: "Live + Movies",
  },
  {
    id: "curated_anime_kitsu",
    name: "Anime Kitsu Addon",
    description: "Stremio Anime & OVA catalog bridge using Kitsu/MAL catalogs.",
    url: "https://anime-kitsu.strem.fun/manifest.json",
    kind: "stremio_addon",
    shortcode: "kitsu",
    languages: ["ja", "en", "all"],
    categories: ["Anime"],
    badge: "Anime",
  },
  {
    id: "curated_comet",
    name: "Comet Fast Indexer",
    description: "Clean Stremio indexer for high-bitrate movies & series.",
    url: "https://comet.elfhosted.com/manifest.json",
    kind: "stremio_addon",
    shortcode: "comet",
    languages: ["en", "all"],
    categories: ["Torrents", "Movies", "TV Series"],
    badge: "4K Indexer",
  },
];

const DEFAULT_REPOS: PluginRepoSource[] = [
  {
    id: "csx_repo",
    name: "SaurabhKaperwan CSX Repo",
    url: "https://cdn.jsdelivr.net/gh/SaurabhKaperwan/CSX@builds/plugins.json",
    kind: "cs_plugins",
    isBuiltin: true,
    lastSyncedAtMs: 0,
    discoveredCount: 0,
  },
  {
    id: "phisher_repo",
    name: "Phisher98 Extensions Repo",
    url: "https://cdn.jsdelivr.net/gh/phisher98/cloudstream-extensions-phisher@builds/plugins.json",
    kind: "cs_plugins",
    isBuiltin: true,
    lastSyncedAtMs: 0,
    discoveredCount: 0,
  },
];

export function resolveRepoShortcodeOrUrl(input: string): string {
  const raw = input.trim();
  const hit = CURATED_REPOS_CATALOG.find(
    (c) => c.shortcode.toLowerCase() === raw.toLowerCase(),
  );
  if (hit) return hit.url;
  const ghBlob = /^https?:\/\/github\.com\/([^/]+)\/([^/]+)\/blob\/(.+)$/i.exec(raw);
  if (ghBlob) {
    return `https://raw.githubusercontent.com/${ghBlob[1]}/${ghBlob[2]}/${ghBlob[3]}`;
  }
  return raw;
}

export function inferJsPluginMetadata(
  scriptCode: string,
  sourceUrl = "",
): {
  id: string;
  name: string;
  version: string;
  kind: ExtensionKind;
  description: string;
  types: string[];
} {
  const metaTag = (tag: string): string | null => {
    const m = new RegExp(`//\\s*@${tag}\\s+([^\\r\\n]+)`, "i").exec(scriptCode);
    return m?.[1]?.trim() || null;
  };
  const propStr = (key: string): string | null => {
    const m = new RegExp(`\\b${key}\\s*[:=]\\s*["'\`]([^"'\`\\r\\n]+)["'\`]`).exec(
      scriptCode,
    );
    return m?.[1]?.trim() || null;
  };
  const fileHint = sourceUrl
    .split("?")[0]
    .split("/")
    .pop()
    ?.replace(/\.[a-z0-9]+$/i, "")
    ?.replace(/[_-]+/g, " ")
    .trim();

  const name = metaTag("name") || propStr("name") || fileHint || "Custom JS Plugin";
  const id =
    (metaTag("id") || propStr("id") || name)
      .toLowerCase()
      .replace(/[^a-z0-9_]+/g, "_")
      .replace(/^_+|_+$/g, "") || `js_${Date.now()}`;
  const version = metaTag("version") || propStr("version") || "1.0.0";
  const description = metaTag("description") || propStr("site") || "";
  const explicitKind = (metaTag("kind") || "").toLowerCase();

  let kind: ExtensionKind = "js_video_provider";
  if (
    explicitKind.includes("manga") ||
    /\b(?:popularManga|getPopularManga|searchManga|getMangaDetail|getChapterList|getPageList)\b/.test(
      scriptCode,
    )
  ) {
    kind = "js_manga_plugin";
  } else if (
    explicitKind.includes("novel") ||
    /\b(?:popularNovels|searchNovels|parseNovel|parseChapter)\b/.test(scriptCode)
  ) {
    kind = "js_novel_plugin";
  }

  const rawTypes = (metaTag("types") || metaTag("tvTypes") || "")
    .split(/[,|/\s]+/)
    .map((s) => s.trim().toLowerCase())
    .filter(Boolean)
    .map((t) => (t === "tv" ? "series" : t));

  const types =
    rawTypes.length > 0
      ? Array.from(new Set(rawTypes))
      : kind === "js_manga_plugin"
        ? ["manga"]
        : kind === "js_novel_plugin"
          ? ["novel"]
          : ["movie", "series", "anime"];

  return { id, name, version, kind, description, types };
}

function serverPrefix(kind: ExtensionKind): string {
  switch (kind) {
    case "cs3_plugin":
      return "cs3_";
    case "stremio_addon":
      return "stremio_";
    case "js_manga_plugin":
      return "jsmanga_";
    case "js_novel_plugin":
      return "jsnov_";
    default:
      return "js_";
  }
}

async function fetchJsonWithMirrors(url: string, timeoutMs = 15_000): Promise<unknown> {
  const candidates = buildGitHubMirrorCandidates(url);
  let lastErr: Error | null = null;
  for (const cand of candidates) {
    try {
      const resp = await fetch(cand, {
        headers: { Accept: "application/json", "User-Agent": CHROME_UA },
        signal: AbortSignal.timeout(timeoutMs),
      });
      if (!resp.ok) throw new Error(`HTTP ${resp.status} from ${cand}`);
      return await resp.json();
    } catch (err) {
      lastErr = err instanceof Error ? err : new Error(String(err));
    }
  }
  throw lastErr ?? new Error(`Failed fetching JSON from ${url}`);
}

interface PersistedState {
  repos: PluginRepoSource[];
  installed: InstalledExtensionPlugin[];
  externalEntries: ExternalRepoPluginEntry[];
}

class ExtensionRegistryManager {
  private rootDir = path.join(os.tmpdir(), "zenkai_extensions_default");
  private initialized = false;
  private repos: PluginRepoSource[] = [...DEFAULT_REPOS];
  private installed: InstalledExtensionPlugin[] = [];
  private externalEntries: ExternalRepoPluginEntry[] = [];

  init(baseDataDir?: string): void {
    if (!baseDataDir && this.initialized) return;
    const resolvedBase = baseDataDir || this.resolveDefaultDataDir();
    this.rootDir = path.join(resolvedBase, "zenkai_extensions");
    fs.mkdirSync(path.join(this.rootDir, "cs3"), { recursive: true });
    fs.mkdirSync(path.join(this.rootDir, "js"), { recursive: true });
    cs3Runtime.setWorkDir(path.join(this.rootDir, "cs3_host"));
    this.loadFromDisk();
    this.initialized = true;
  }

  private resolveDefaultDataDir(): string {
    try {
      // Lazy electron import so pure unit tests without electron mock keep working cleanly
      // eslint-disable-next-line @typescript-eslint/no-require-imports
      const { app } = require("electron") as { app?: { getPath?: (name: string) => string } };
      if (app?.getPath) return app.getPath("userData");
    } catch {}
    return os.tmpdir();
  }

  private ensureInit(): void {
    if (!this.initialized) {
      this.init();
    }
  }

  private stateFilePath(): string {
    return path.join(this.rootDir, "registry.json");
  }

  private loadFromDisk(): void {
    const file = this.stateFilePath();
    if (!fs.existsSync(file)) {
      this.repos = DEFAULT_REPOS.map((r) => ({ ...r }));
      this.installed = [];
      this.externalEntries = [];
      return;
    }
    try {
      const parsed = JSON.parse(fs.readFileSync(file, "utf8")) as Partial<PersistedState>;
      this.repos = Array.isArray(parsed.repos) && parsed.repos.length > 0
        ? parsed.repos
        : DEFAULT_REPOS.map((r) => ({ ...r }));
      this.installed = Array.isArray(parsed.installed) ? parsed.installed : [];
      this.externalEntries = Array.isArray(parsed.externalEntries)
        ? parsed.externalEntries
        : [];
    } catch {
      this.repos = DEFAULT_REPOS.map((r) => ({ ...r }));
      this.installed = [];
      this.externalEntries = [];
    }
  }

  private persist(): void {
    this.ensureInit();
    const payload: PersistedState = {
      repos: this.repos,
      installed: this.installed,
      externalEntries: this.externalEntries,
    };
    fs.writeFileSync(this.stateFilePath(), JSON.stringify(payload, null, 2), "utf8");
  }

  getRepos(): PluginRepoSource[] {
    this.ensureInit();
    return this.repos;
  }

  getInstalled(): InstalledExtensionPlugin[] {
    this.ensureInit();
    return this.installed;
  }

  getCatalogEntries(): ExternalRepoPluginEntry[] {
    this.ensureInit();
    return this.externalEntries;
  }

  findInstalledByServerId(serverId: string): InstalledExtensionPlugin | undefined {
    this.ensureInit();
    const norm = serverId.trim().toLowerCase();
    return this.installed.find(
      (ext) =>
        ext.serverId.toLowerCase() === norm || ext.id.toLowerCase() === norm,
    );
  }

  async addRepo(rawInput: string, customName?: string): Promise<PluginRepoSource> {
    this.ensureInit();
    const resolvedUrl = resolveRepoShortcodeOrUrl(rawInput);
    if (!/^https?:\/\//i.test(resolvedUrl)) {
      throw new Error("Repository URL must start with http:// or https:// or be a valid shortcode (e.g. csx, phisher, torrentio)");
    }
    const existing = this.repos.find(
      (r) => r.url.toLowerCase() === resolvedUrl.toLowerCase(),
    );
    if (existing) {
      await this.syncRepo(existing.id);
      return this.repos.find((r) => r.id === existing.id) ?? existing;
    }

    const curatedMatch = CURATED_REPOS_CATALOG.find(
      (c) => c.url.toLowerCase() === resolvedUrl.toLowerCase(),
    );
    const isStremio = resolvedUrl.toLowerCase().endsWith("manifest.json");
    const repo: PluginRepoSource = {
      id: `repo_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
      name:
        customName?.trim() ||
        curatedMatch?.name ||
        new URL(resolvedUrl).hostname.replace(/^www\./, ""),
      url: resolvedUrl,
      kind: isStremio ? "stremio_addon" : "auto",
      isBuiltin: false,
      lastSyncedAtMs: 0,
      discoveredCount: 0,
    };
    this.repos = [...this.repos, repo];
    this.persist();
    await this.syncRepo(repo.id);
    return this.repos.find((r) => r.id === repo.id) ?? repo;
  }

  async removeRepo(repoId: string): Promise<void> {
    this.ensureInit();
    const target = this.repos.find((r) => r.id === repoId);
    if (!target) return;
    this.repos = this.repos.filter((r) => r.id !== repoId);
    this.externalEntries = this.externalEntries.filter(
      (e) => e.repoUrl.toLowerCase() !== target.url.toLowerCase(),
    );
    this.persist();
  }

  async syncRepo(repoId?: string): Promise<{ syncedRepos: number; entryCount: number }> {
    this.ensureInit();
    const targets = repoId
      ? this.repos.filter((r) => r.id === repoId)
      : this.repos;

    for (const repo of targets) {
      try {
        const discovered = await this.fetchRepoPluginList(repo.url, repo.name);
        // If someone added a direct Stremio manifest.json as a repo, auto-install the addon cleanly too
        if (repo.url.toLowerCase().endsWith("manifest.json")) {
          const stremio = await this.installStremioUrl(repo.url, repo.url);
          repo.name = stremio.name;
        }
        this.externalEntries = [
          ...this.externalEntries.filter(
            (e) => e.repoUrl.toLowerCase() !== repo.url.toLowerCase(),
          ),
          ...discovered,
        ];
        repo.discoveredCount = discovered.length;
        repo.lastSyncedAtMs = Date.now();
        repo.lastError = undefined;
        logBuffer.ok("Extensions", `Synced ${repo.name}: ${discovered.length} plugin(s)`);
      } catch (err) {
        repo.lastError = err instanceof Error ? err.message : String(err);
        logBuffer.warn("Extensions", `Sync failed (${repo.name}): ${repo.lastError}`);
      }
    }
    this.persist();
    return { syncedRepos: targets.length, entryCount: this.externalEntries.length };
  }

  private async fetchRepoPluginList(
    repoUrl: string,
    fallbackRepoName: string,
    depth = 0,
  ): Promise<ExternalRepoPluginEntry[]> {
    const data = await fetchJsonWithMirrors(repoUrl, 15_000);

    // Format 1: plugins.json JSON Array
    if (Array.isArray(data)) {
      const entries: ExternalRepoPluginEntry[] = [];
      for (const raw of data) {
        if (!raw || typeof raw !== "object") continue;
        const item = raw as Record<string, unknown>;
        const name = String(item.name ?? item.internalName ?? "").trim();
        const downloadUrl = String(item.url ?? item.downloadUrl ?? item.scriptUrl ?? "").trim();
        if (!name || !downloadUrl) continue;
        const isJs = downloadUrl.toLowerCase().includes(".js");
        const tvTypes = Array.isArray(item.tvTypes)
          ? item.tvTypes.map((x) => String(x))
          : [];
        entries.push({
          name,
          internalName: String(item.internalName ?? name).trim(),
          version: String(item.version ?? "1"),
          description: String(item.description ?? "").trim(),
          authors: Array.isArray(item.authors)
            ? item.authors.map((a) => String(a))
            : [],
          status: typeof item.status === "number" ? item.status : 1,
          downloadUrl,
          iconUrl: String(item.iconUrl ?? "").trim(),
          repoName: fallbackRepoName,
          repoUrl,
          pluginKind: isJs ? "js_video_provider" : "cs3_plugin",
          lang: String(item.language ?? item.lang ?? "en").trim(),
          tvTypes,
          fileSizeBytes: Number(item.fileSize ?? 0) || 0,
          repositoryUrl: String(item.repositoryUrl ?? "").trim(),
        });
      }
      return entries;
    }

    // Format 2: CloudStream repo.json ({ name, pluginLists: [...] }) or nested repos
    if (data && typeof data === "object") {
      const obj = data as Record<string, unknown>;
      const resolvedName = String(obj.name ?? fallbackRepoName).trim() || fallbackRepoName;
      if (Array.isArray(obj.pluginLists) && depth < 2) {
        const subUrls = obj.pluginLists.map((u) => String(u).trim()).filter(Boolean);
        const batches = await Promise.all(
          subUrls.map((sub) =>
            this.fetchRepoPluginList(sub, resolvedName, depth + 1)
              .then((items) => items.map((it) => ({ ...it, repoUrl })))
              .catch(() => [] as ExternalRepoPluginEntry[]),
          ),
        );
        return batches.flat();
      }

      // Format 3: Stremio Addon manifest.json
      if (typeof obj.id === "string" && typeof obj.name === "string" && Array.isArray(obj.resources)) {
        return [
          {
            name: obj.name,
            internalName: obj.id,
            version: String(obj.version ?? "1.0.0"),
            description: String(obj.description ?? ""),
            authors: [],
            status: 1,
            downloadUrl: repoUrl,
            iconUrl: String(obj.logo ?? obj.icon ?? ""),
            repoName: obj.name,
            repoUrl,
            pluginKind: "stremio_addon",
            lang: "universal",
            tvTypes: Array.isArray(obj.types) ? obj.types.map((t) => String(t)) : ["movie", "series"],
            fileSizeBytes: 0,
            repositoryUrl: "",
          },
        ];
      }
    }

    return [];
  }

  async installFromRepoEntry(entry: ExternalRepoPluginEntry): Promise<InstalledExtensionPlugin> {
    if (
      entry.pluginKind === "stremio_addon" ||
      entry.downloadUrl.toLowerCase().endsWith("manifest.json")
    ) {
      return this.installStremioUrl(entry.downloadUrl, entry.repoUrl, entry);
    }
    if (entry.downloadUrl.toLowerCase().endsWith(".js")) {
      return this.installJsUrl(entry.downloadUrl, entry.repoUrl);
    }
    return this.installCs3Url(entry.downloadUrl, entry);
  }

  async installFromUrlOrFile(input: {
    url?: string;
    localPath?: string;
    entry?: ExternalRepoPluginEntry;
  }): Promise<InstalledExtensionPlugin> {
    this.ensureInit();
    if (input.entry) {
      return this.installFromRepoEntry(input.entry);
    }
    if (input.localPath?.trim()) {
      const localFile = input.localPath.trim();
      if (!fs.existsSync(localFile)) {
        throw new Error(`File not found: ${localFile}`);
      }
      if (localFile.toLowerCase().endsWith(".js")) {
        const code = fs.readFileSync(localFile, "utf8");
        return this.installJsCode(code, path.basename(localFile), "");
      }
      return this.installLocalCs3File(localFile);
    }

    const url = resolveRepoShortcodeOrUrl(input.url ?? "");
    if (!url) throw new Error("Missing extension URL or file path");

    const lower = url.toLowerCase().split("?")[0];
    if (lower.endsWith("manifest.json")) {
      return this.installStremioUrl(url);
    }
    if (lower.endsWith(".js")) {
      return this.installJsUrl(url);
    }
    if (lower.endsWith(".cs3")) {
      return this.installCs3Url(url);
    }

    // Try sniffing Stremio /manifest.json vs CloudStream plugins.json
    const maybeStremio = `${url.replace(/\/+$/, "")}/manifest.json`;
    try {
      const probe = (await fetchJsonWithMirrors(maybeStremio, 8_000)) as Record<string, unknown>;
      if (typeof probe?.id === "string" && Array.isArray(probe?.resources)) {
        return this.installStremioUrl(maybeStremio);
      }
    } catch {}

    throw new Error(
      "URL must point to a .cs3 plugin, .js plugin, or Stremio manifest.json. To add a repository URL (plugins.json / repo.json), add it under Repositories.",
    );
  }

  async installLocalCs3File(sourcePath: string): Promise<InstalledExtensionPlugin> {
    this.ensureInit();
    const meta = inspectCs3File(sourcePath, path.basename(sourcePath, ".cs3"));
    const serverId = `${serverPrefix("cs3_plugin")}${meta.id}`;
    const destPath = path.join(this.rootDir, "cs3", `${serverId}.cs3`);
    fs.copyFileSync(sourcePath, destPath);
    const stat = fs.statSync(destPath);
    return this.finalizeCs3Install({
      meta,
      serverId,
      destPath,
      sourceUrl: "",
      repoUrl: "",
      lang: "",
      fileSizeBytes: stat.size,
      fallbackIcon: meta.iconUrl,
      fallbackAuthor: meta.authors.join(", "),
      fallbackDesc: meta.description,
    });
  }

  async installCs3Url(
    downloadUrl: string,
    repoEntry?: ExternalRepoPluginEntry,
  ): Promise<InstalledExtensionPlugin> {
    this.ensureInit();
    const tempId = `tmp_${Date.now()}`;
    const tmpPath = path.join(this.rootDir, "cs3", `${tempId}.cs3.tmp`);
    const buf = await downloadFileWithMirrors(downloadUrl, tmpPath);
    const meta = inspectCs3Buffer(buf, repoEntry?.name ?? "", downloadUrl);
    const id =
      (repoEntry?.internalName || meta.id)
        .toLowerCase()
        .replace(/[^a-z0-9_]+/g, "_")
        .replace(/^_+|_+$/g, "") || meta.id;
    const serverId = `${serverPrefix("cs3_plugin")}${id}`;
    const destPath = path.join(this.rootDir, "cs3", `${serverId}.cs3`);
    fs.writeFileSync(destPath, buf);
    try {
      fs.unlinkSync(tmpPath);
    } catch {}

    return this.finalizeCs3Install({
      meta: { ...meta, id },
      serverId,
      destPath,
      sourceUrl: downloadUrl,
      repoUrl: repoEntry?.repoUrl ?? "",
      lang: repoEntry?.lang ?? "",
      fileSizeBytes: buf.length || repoEntry?.fileSizeBytes || 0,
      fallbackIcon: repoEntry?.iconUrl || meta.iconUrl,
      fallbackAuthor: (repoEntry?.authors ?? meta.authors).join(", "),
      fallbackDesc: repoEntry?.description || meta.description,
    });
  }

  private async finalizeCs3Install(params: {
    meta: ReturnType<typeof inspectCs3Buffer>;
    serverId: string;
    destPath: string;
    sourceUrl: string;
    repoUrl: string;
    lang: string;
    fileSizeBytes: number;
    fallbackIcon: string;
    fallbackAuthor: string;
    fallbackDesc: string;
  }): Promise<InstalledExtensionPlugin> {
    const { meta, serverId, destPath } = params;
    let resolvedTypes = meta.types.length > 0 ? meta.types : ["movie", "series"];
    let cs3LoadError: string | undefined;

    try {
      const apis = await cs3Runtime.loadPlugin(serverId, destPath, meta.entryClassName);
      if (apis.length > 0) {
        const apiTypes = apis.flatMap((a) => a.supportedTypes);
        if (apiTypes.length > 0) {
          const { mapTvTypesToZenkai } = await import("./cs3-runtime");
          resolvedTypes = mapTvTypesToZenkai(apiTypes);
        }
        if (!params.lang && apis[0].lang) {
          params.lang = apis[0].lang;
        }
      }
      logBuffer.ok("CS3", `Installed & loaded ${meta.name} (${apis.length} provider API(s))`);
    } catch (err) {
      cs3LoadError = err instanceof Error ? err.message : String(err);
      logBuffer.warn("CS3", `Installed ${meta.name}, runtime load warning: ${cs3LoadError}`);
    }

    const plugin: InstalledExtensionPlugin = {
      id: meta.id,
      serverId,
      name: meta.name,
      kind: "cs3_plugin",
      version: meta.version,
      manifestUrl: "",
      sourceUrl: params.sourceUrl,
      pluginFilePath: destPath,
      entryClassName: meta.entryClassName,
      iconUrl: params.fallbackIcon,
      author: params.fallbackAuthor,
      description: params.fallbackDesc,
      types: resolvedTypes,
      idPrefixes: [],
      enabled: true,
      repoUrl: params.repoUrl,
      lang: params.lang || "en",
      fileSizeBytes: params.fileSizeBytes,
      cs3LoadError,
    };

    this.upsertInstalled(plugin);
    return plugin;
  }

  async installStremioUrl(
    manifestUrl: string,
    repoUrl = "",
    entry?: ExternalRepoPluginEntry,
  ): Promise<InstalledExtensionPlugin> {
    this.ensureInit();
    const raw = (await fetchJsonWithMirrors(manifestUrl, 12_000)) as {
      id?: string;
      name?: string;
      version?: string;
      description?: string;
      logo?: string;
      icon?: string;
      types?: string[];
      idPrefixes?: string[];
      catalogs?: Array<{
        type?: string;
        id?: string;
        name?: string;
        extra?: Array<{ name?: string }>;
        extraSupported?: string[];
      }>;
    };
    const rawId = (raw?.id ?? entry?.internalName ?? "").trim();
    const name = (raw?.name ?? entry?.name ?? "").trim();
    if (!rawId || !name) {
      throw new Error("Invalid Stremio manifest.json (missing id or name)");
    }
    const id = rawId
      .toLowerCase()
      .replace(/[^a-z0-9_]+/g, "_")
      .replace(/^_+|_+$/g, "");
    const catalogs: StremioCatalogMeta[] = Array.isArray(raw.catalogs)
      ? raw.catalogs
          .filter((c) => c?.id && c?.type)
          .map((c) => {
            const extraNames = [
              ...(Array.isArray(c.extra) ? c.extra.map((e) => e.name ?? "") : []),
              ...(Array.isArray(c.extraSupported) ? c.extraSupported : []),
            ].map((s) => s.toLowerCase());
            return {
              id: String(c.id),
              type: String(c.type),
              name: String(c.name || c.id),
              supportsSearch: extraNames.includes("search"),
            };
          })
      : [];

    const types = Array.from(
      new Set([
        ...(Array.isArray(raw.types) ? raw.types.map((t) => String(t).toLowerCase()) : ["movie", "series"]),
        ...catalogs.map((c) => `stremio_cat:${c.type.toLowerCase()}`),
      ]),
    );

    const serverId = `${serverPrefix("stremio_addon")}${id}`;
    const plugin: InstalledExtensionPlugin = {
      id,
      serverId,
      name,
      kind: "stremio_addon",
      version: String(raw.version ?? entry?.version ?? "1.0.0"),
      manifestUrl,
      sourceUrl: manifestUrl.replace(/\/manifest\.json(?:\?.*)?$/i, ""),
      pluginFilePath: "",
      entryClassName: "",
      iconUrl: String(raw.logo ?? raw.icon ?? entry?.iconUrl ?? ""),
      author: entry?.authors?.join(", ") ?? "",
      description: String(raw.description ?? entry?.description ?? ""),
      types,
      idPrefixes: Array.isArray(raw.idPrefixes) ? raw.idPrefixes.map((p) => String(p)) : ["tt"],
      enabled: true,
      repoUrl,
      lang: entry?.lang || "universal",
      fileSizeBytes: 0,
      stremioCatalogs: catalogs,
    };

    this.upsertInstalled(plugin);
    logBuffer.ok("Extensions", `Installed Stremio addon: ${plugin.name} (${catalogs.length} catalog(s))`);
    return plugin;
  }

  async installJsUrl(scriptUrl: string, repoUrl = ""): Promise<InstalledExtensionPlugin> {
    this.ensureInit();
    const candidates = buildGitHubMirrorCandidates(scriptUrl);
    let code = "";
    let lastErr: Error | null = null;
    for (const c of candidates) {
      try {
        const res = await fetch(c, {
          headers: { "User-Agent": CHROME_UA },
          signal: AbortSignal.timeout(15_000),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        code = await res.text();
        break;
      } catch (err) {
        lastErr = err instanceof Error ? err : new Error(String(err));
      }
    }
    if (!code.trim()) {
      throw lastErr ?? new Error(`Empty JS plugin from ${scriptUrl}`);
    }
    return this.installJsCode(code, scriptUrl, repoUrl);
  }

  installJsCode(
    scriptCode: string,
    sourceUrl = "",
    repoUrl = "",
  ): InstalledExtensionPlugin {
    this.ensureInit();
    const meta = inferJsPluginMetadata(scriptCode, sourceUrl);
    const serverId = `${serverPrefix(meta.kind)}${meta.id}`;
    const destPath = path.join(this.rootDir, "js", `${serverId}.js`);
    fs.writeFileSync(destPath, scriptCode, "utf8");

    const plugin: InstalledExtensionPlugin = {
      id: meta.id,
      serverId,
      name: meta.name,
      kind: meta.kind,
      version: meta.version,
      manifestUrl: "",
      sourceUrl,
      pluginFilePath: destPath,
      entryClassName: "",
      iconUrl: "",
      author: "",
      description: meta.description,
      types: meta.types,
      idPrefixes: [],
      enabled: true,
      repoUrl,
      lang: "en",
      fileSizeBytes: Buffer.byteLength(scriptCode, "utf8"),
    };
    this.upsertInstalled(plugin);
    logBuffer.ok("Extensions", `Installed JS plugin: ${plugin.name}`);
    return plugin;
  }

  private upsertInstalled(plugin: InstalledExtensionPlugin): void {
    const idx = this.installed.findIndex((p) => p.serverId === plugin.serverId);
    if (idx >= 0) {
      this.installed = [
        ...this.installed.slice(0, idx),
        plugin,
        ...this.installed.slice(idx + 1),
      ];
    } else {
      this.installed = [...this.installed, plugin];
    }
    this.persist();
  }

  async setEnabled(serverId: string, enabled: boolean): Promise<InstalledExtensionPlugin | null> {
    this.ensureInit();
    const idx = this.installed.findIndex((p) => p.serverId === serverId);
    if (idx < 0) return null;
    const updated = { ...this.installed[idx], enabled };
    if (updated.kind === "cs3_plugin") {
      if (enabled && updated.pluginFilePath && fs.existsSync(updated.pluginFilePath)) {
        try {
          await cs3Runtime.loadPlugin(updated.serverId, updated.pluginFilePath, updated.entryClassName);
          updated.cs3LoadError = undefined;
        } catch (err) {
          updated.cs3LoadError = err instanceof Error ? err.message : String(err);
        }
      } else if (!enabled) {
        await cs3Runtime.unloadPlugin(updated.serverId);
      }
    }
    this.installed = [
      ...this.installed.slice(0, idx),
      updated,
      ...this.installed.slice(idx + 1),
    ];
    this.persist();
    return updated;
  }

  async uninstall(serverId: string): Promise<void> {
    this.ensureInit();
    const target = this.installed.find((p) => p.serverId === serverId);
    if (!target) return;
    if (target.kind === "cs3_plugin") {
      await cs3Runtime.unloadPlugin(serverId);
    }
    if (target.pluginFilePath && fs.existsSync(target.pluginFilePath)) {
      try {
        fs.unlinkSync(target.pluginFilePath);
      } catch {}
    }
    this.installed = this.installed.filter((p) => p.serverId !== serverId);
    this.persist();
  }

  async preloadEnabledCs3Plugins(): Promise<void> {
    this.ensureInit();
    const cs3List = this.installed.filter(
      (p) => p.kind === "cs3_plugin" && p.enabled && p.pluginFilePath && fs.existsSync(p.pluginFilePath),
    );
    if (cs3List.length === 0) return;

    let changed = false;
    for (const ext of cs3List) {
      try {
        await cs3Runtime.loadPlugin(ext.serverId, ext.pluginFilePath, ext.entryClassName);
        if (ext.cs3LoadError) {
          ext.cs3LoadError = undefined;
          changed = true;
        }
      } catch (err) {
        const msg = err instanceof Error ? err.message : String(err);
        if (ext.cs3LoadError !== msg) {
          ext.cs3LoadError = msg;
          changed = true;
        }
      }
    }
    if (changed) this.persist();
  }
}

export const extensionRegistry = new ExtensionRegistryManager();
