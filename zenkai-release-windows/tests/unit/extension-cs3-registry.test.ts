import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import zlib from "node:zlib";
import { afterEach, describe, expect, it } from "vitest";
import {
  buildGitHubMirrorCandidates,
  inspectCs3Buffer,
  mapTvTypesToZenkai,
  resolveCs3RuntimeDir,
} from "../../src/main/local-server/cs3-runtime";
import {
  filterItemsByCategories,
  type ExtensionCatalogItem,
} from "../../src/main/local-server/extension-browse";
import {
  CURATED_REPOS_CATALOG,
  extensionRegistry,
  inferJsPluginMetadata,
  resolveRepoShortcodeOrUrl,
} from "../../src/main/local-server/extension-registry";

function crc32(buf: Buffer): number {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    c ^= buf[i];
    for (let k = 0; k < 8; k++) {
      c = (c >>> 1) ^ (c & 1 ? 0xedb88320 : 0);
    }
  }
  return (c ^ 0xffffffff) >>> 0;
}

function buildMinimalZip(entries: Array<{ name: string; content: Buffer; compress?: boolean }>): Buffer {
  const localChunks: Buffer[] = [];
  const centralChunks: Buffer[] = [];
  let offset = 0;

  for (const entry of entries) {
    const nameBuf = Buffer.from(entry.name, "utf8");
    const method = entry.compress ? 8 : 0;
    const payload = entry.compress ? zlib.deflateRawSync(entry.content) : entry.content;
    const crc = crc32(entry.content);

    const local = Buffer.alloc(30 + nameBuf.length);
    local.writeUInt32LE(0x04034b50, 0);
    local.writeUInt16LE(20, 4);
    local.writeUInt16LE(0, 6);
    local.writeUInt16LE(method, 8);
    local.writeUInt16LE(0, 10);
    local.writeUInt16LE(0, 12);
    local.writeUInt32LE(crc, 14);
    local.writeUInt32LE(payload.length, 18);
    local.writeUInt32LE(entry.content.length, 22);
    local.writeUInt16LE(nameBuf.length, 26);
    local.writeUInt16LE(0, 28);
    nameBuf.copy(local, 30);

    const central = Buffer.alloc(46 + nameBuf.length);
    central.writeUInt32LE(0x02014b50, 0);
    central.writeUInt16LE(20, 4);
    central.writeUInt16LE(20, 6);
    central.writeUInt16LE(0, 8);
    central.writeUInt16LE(method, 10);
    central.writeUInt16LE(0, 12);
    central.writeUInt16LE(0, 14);
    central.writeUInt32LE(crc, 16);
    central.writeUInt32LE(payload.length, 20);
    central.writeUInt32LE(entry.content.length, 24);
    central.writeUInt16LE(nameBuf.length, 28);
    central.writeUInt16LE(0, 30);
    central.writeUInt16LE(0, 32);
    central.writeUInt16LE(0, 34);
    central.writeUInt16LE(0, 36);
    central.writeUInt32LE(0, 38);
    central.writeUInt32LE(offset, 42);
    nameBuf.copy(central, 46);

    localChunks.push(local, payload);
    centralChunks.push(central);
    offset += local.length + payload.length;
  }

  const centralDir = Buffer.concat(centralChunks);
  const eocd = Buffer.alloc(22);
  eocd.writeUInt32LE(0x06054b50, 0);
  eocd.writeUInt16LE(0, 4);
  eocd.writeUInt16LE(0, 6);
  eocd.writeUInt16LE(entries.length, 8);
  eocd.writeUInt16LE(entries.length, 10);
  eocd.writeUInt32LE(centralDir.length, 12);
  eocd.writeUInt32LE(offset, 16);
  eocd.writeUInt16LE(0, 20);

  return Buffer.concat([...localChunks, centralDir, eocd]);
}

describe("CloudStream CS3 runtime & extension registry", () => {
  const tempDirs: string[] = [];

  afterEach(() => {
    for (const dir of tempDirs.splice(0)) {
      fs.rmSync(dir, { recursive: true, force: true });
    }
  });

  it("inspects deflated .cs3 plugin archives cleanly in pure Node", () => {
    const manifest = JSON.stringify({
      name: "TestStreamHD",
      version: 14,
      pluginClassName: "com.example.TestStreamPlugin",
      description: "High bitrate sample provider",
      authors: ["Zenkai"],
      tvTypes: ["Movie", "TvSeries", "AnimeMovie"],
    });
    const fakeDex = Buffer.concat([Buffer.from("dex\n039\0"), Buffer.alloc(48, 1)]);
    const archive = buildMinimalZip([
      { name: "manifest.json", content: Buffer.from(manifest, "utf8"), compress: true },
      { name: "classes.dex", content: fakeDex, compress: true },
    ]);

    const parsed = inspectCs3Buffer(archive, "FallbackName");
    expect(parsed.name).toBe("TestStreamHD");
    expect(parsed.version).toBe("14");
    expect(parsed.entryClassName).toBe("com.example.TestStreamPlugin");
    expect(parsed.hasClassesDex).toBe(true);
    expect(parsed.types).toEqual(expect.arrayContaining(["movie", "series", "anime"]));
  });

  it("rejects non-ZIP buffers safely when inspecting .cs3 plugins", () => {
    expect(() => inspectCs3Buffer(Buffer.from("not a zip archive at all ".repeat(4)))).toThrow(
      /Invalid \.cs3 plugin archive/i,
    );
  });

  it("maps CloudStream tvTypes to normalized Zenkai categories", () => {
    expect(mapTvTypesToZenkai(["Movie", "TvSeries", "AsianDrama", "Live", "Anime"])).toEqual(
      expect.arrayContaining(["movie", "series", "asiandrama", "live", "anime"]),
    );
    expect(mapTvTypesToZenkai([])).toEqual(["movie", "series"]);
  });

  it("prioritizes jsDelivr mirrors for raw GitHub URLs", () => {
    const candidates = buildGitHubMirrorCandidates(
      "https://raw.githubusercontent.com/SaurabhKaperwan/CSX/builds/plugins.json",
    );
    expect(candidates[0]).toBe(
      "https://cdn.jsdelivr.net/gh/SaurabhKaperwan/CSX@builds/plugins.json",
    );
    expect(candidates[1]).toBe(
      "https://raw.githubusercontent.com/SaurabhKaperwan/CSX/builds/plugins.json",
    );
  });

  it("resolves curated repo shortcodes and GitHub blob URLs", () => {
    const csx = resolveRepoShortcodeOrUrl("csx");
    expect(csx).toContain("SaurabhKaperwan/CSX");
    expect(CURATED_REPOS_CATALOG.some((c) => c.shortcode === "phisher")).toBe(true);

    expect(
      resolveRepoShortcodeOrUrl("https://github.com/org/repo/blob/main/repo.json"),
    ).toBe("https://raw.githubusercontent.com/org/repo/main/repo.json");
  });

  it("infers JS plugin metadata from header tags", () => {
    const code = `
      // @name My Custom Cine Source
      // @id custom_cine
      // @version 2.1.4
      // @description Direct HD links
      function search(q) { return []; }
    `;
    const meta = inferJsPluginMetadata(code, "https://example.com/plugin.js");
    expect(meta.name).toBe("My Custom Cine Source");
    expect(meta.id).toBe("custom_cine");
    expect(meta.version).toBe("2.1.4");
    expect(meta.kind).toBe("js_video_provider");
  });

  it("locates built cs3-runtime host JAR on desktop workspace", () => {
    const dir = resolveCs3RuntimeDir();
    expect(dir).toBeTruthy();
    if (dir) {
      expect(fs.existsSync(path.join(dir, "zenkai-cs3-host.jar"))).toBe(true);
    }
  });

  it("persists, toggles, and uninstalls extensions in an isolated temp directory", async () => {
    const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "zenkai-ext-test-"));
    tempDirs.push(tmp);
    extensionRegistry.init(tmp);

    const installed = extensionRegistry.installJsCode(
      `// @name UnitTestProvider\n// @version 1.0.1\nfunction search(q){ return []; }`,
      "https://example.invalid/unit_provider.js",
    );
    expect(installed.enabled).toBe(true);
    expect(installed.serverId).toBe("js_unittestprovider");
    expect(fs.existsSync(installed.pluginFilePath)).toBe(true);

    const disabled = await extensionRegistry.setEnabled(installed.serverId, false);
    expect(disabled?.enabled).toBe(false);

    await extensionRegistry.uninstall(installed.serverId);
    expect(fs.existsSync(installed.pluginFilePath)).toBe(false);
    expect(extensionRegistry.findInstalledByServerId(installed.serverId)).toBeUndefined();
  });

  it("filters extension catalog items by single and multi-select categories", () => {
    const sample: ExtensionCatalogItem[] = [
      {
        serverId: "cs3_mega",
        pluginName: "Mega",
        title: "Naruto",
        url: "https://ex.invalid/1",
        posterUrl: "",
        year: 2002,
        type: "anime",
        subtitleTag: "",
        qualityTag: "",
        scoreText: null,
        isHorizontal: false,
        tmdbIdHint: null,
        imdbIdHint: null,
      },
      {
        serverId: "cs3_mega",
        pluginName: "Mega",
        title: "Inception",
        url: "https://ex.invalid/2",
        posterUrl: "",
        year: 2010,
        type: "movie",
        subtitleTag: "",
        qualityTag: "",
        scoreText: null,
        isHorizontal: false,
        tmdbIdHint: null,
        imdbIdHint: null,
      },
    ];

    expect(filterItemsByCategories(sample, ["Anime"], ["Anime", "Movies"]).map((x) => x.title)).toEqual([
      "Naruto",
    ]);
    expect(
      filterItemsByCategories(sample, ["Anime", "Movies"], ["Anime", "Movies"]).map((x) => x.title),
    ).toEqual(["Naruto", "Inception"]);
  });
});
