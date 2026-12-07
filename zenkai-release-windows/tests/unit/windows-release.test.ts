import { describe, expect, it } from "vitest";
import { isWindowsReleaseTag, stripReleaseTagVersion } from "../../src/renderer/src/lib/app";
import { parseRelease } from "../../src/renderer/src/lib/changelog";

describe("Windows release tag parsing & changelog formatting", () => {
  it("normalizes win-v* tags cleanly without dropping semver", () => {
    expect(isWindowsReleaseTag("win-v1.1.1")).toBe(true);
    expect(isWindowsReleaseTag("v1.0.5-windows")).toBe(true);
    expect(isWindowsReleaseTag("windows-v1.2.0")).toBe(true);
    expect(isWindowsReleaseTag("v1.7.6")).toBe(false);

    expect(stripReleaseTagVersion("win-v1.1.1")).toBe("1.1.1");
    expect(stripReleaseTagVersion("v1.1.1-windows")).toBe("1.1.1");
    expect(stripReleaseTagVersion("v1.0.5-windows")).toBe("1.0.5");
    expect(stripReleaseTagVersion("desktop-v1.2.0-beta.1")).toBe("1.2.0-beta.1");
    expect(stripReleaseTagVersion("v1.7.6")).toBe("1.7.6");
  });

  it("extracts Windows executable asset details and changelog items from Nyyrox/Zenkai releases", () => {
    const parsed = parseRelease({
      tag_name: "win-v1.1.1",
      name: "Zenkai Windows v1.1.1",
      body: "Windows build with auto app extractor.\n\n## Features\n- **Auto Extractor** — Automatic Windows updates from Nyyrox/Zenkai",
      html_url: "https://github.com/Nyyrox/Zenkai/releases/tag/win-v1.1.1",
      published_at: "2026-12-04T00:00:00Z",
      assets: [
        {
          name: "Zenkai-Desktop-1.1.1-Portable-x64.exe",
          size: 138646718,
          browser_download_url:
            "https://github.com/Nyyrox/Zenkai/releases/download/win-v1.1.1/Zenkai-Desktop-1.1.1-Portable-x64.exe",
        },
      ],
    });

    expect(parsed.version).toBe("1.1.1");
    expect(parsed.downloadName).toBe("Zenkai-Desktop-1.1.1-Portable-x64.exe");
    expect(parsed.downloadSize).toBe(138646718);
    expect(parsed.creditRepo).toBe("johan-droid/Zenkai-Desktop-");
    expect(parsed.highlights[0]?.title).toBe("Auto Extractor");
  });
});
