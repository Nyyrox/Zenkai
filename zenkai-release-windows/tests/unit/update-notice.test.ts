import { beforeEach, describe, expect, it } from "vitest";
import {
  formatReleaseDate,
  isUpdateNoticeVisible,
  persistDismissedVersion,
  readDismissedVersion,
  shouldShowUpdateNotice,
  summarizeReleaseNotes,
} from "../../src/renderer/src/lib/updateNotice";
import type { IpcEvents } from "../../src/shared/ipc-contract";

type UpdateStatus = IpcEvents["updater:status"];

/** Minimal in-memory Storage stand-in (no production mocks involved). */
function memoryStorage(): Pick<Storage, "getItem" | "setItem" | "removeItem"> {
  const map = new Map<string, string>();
  return {
    getItem: (k: string) => map.get(k) ?? null,
    setItem: (k: string, v: string) => void map.set(k, v),
    removeItem: (k: string) => void map.delete(k),
  };
}

describe("update notice visibility rules", () => {
  it("shows the popup when a newer stable version is available", () => {
    const status: UpdateStatus = {
      status: "available",
      version: "1.0.8",
      currentVersion: "1.0.7",
      notes: "Fixes",
    };
    expect(shouldShowUpdateNotice(status, null)).toBe(true);
  });

  it("does not show a popup when the application is up to date", () => {
    expect(shouldShowUpdateNotice({ status: "not-available" }, null)).toBe(false);
    expect(shouldShowUpdateNotice({ status: "idle" }, null)).toBe(false);
    expect(shouldShowUpdateNotice({ status: "checking" }, null)).toBe(false);
  });

  it("hides a new-version popup the user dismissed for the same version", () => {
    const status: UpdateStatus = { status: "available", version: "1.0.8" };
    expect(shouldShowUpdateNotice(status, "1.0.8")).toBe(false);
  });

  it("shows the popup again when a different version becomes available after dismissal", () => {
    const status: UpdateStatus = { status: "available", version: "1.0.9" };
    expect(shouldShowUpdateNotice(status, "1.0.8")).toBe(true);
  });

  it("never suppresses download, downloaded, or error states via dismissal", () => {
    expect(shouldShowUpdateNotice({ status: "downloading", progress: 40 }, "1.0.8")).toBe(true);
    expect(shouldShowUpdateNotice({ status: "downloaded", version: "1.0.8" }, "1.0.8")).toBe(true);
    expect(shouldShowUpdateNotice({ status: "error", error: "boom" }, "1.0.8")).toBe(true);
  });

  it("treats duplicate update events for the same version as non-new", () => {
    const first: UpdateStatus = { status: "available", version: "1.0.8", notes: "a" };
    const duplicate: UpdateStatus = { status: "available", version: "1.0.8", notes: "a" };
    // After the user dismisses the first event, the duplicate must stay hidden.
    expect(shouldShowUpdateNotice(first, null)).toBe(true);
    expect(shouldShowUpdateNotice(duplicate, "1.0.8")).toBe(false);
  });
});

describe("dismissal persistence", () => {
  let storage: ReturnType<typeof memoryStorage>;

  beforeEach(() => {
    storage = memoryStorage();
  });

  it("round-trips the dismissed version", () => {
    persistDismissedVersion("1.0.8", storage);
    expect(readDismissedVersion(storage)).toBe("1.0.8");
  });

  it("clears the dismissal when set to null", () => {
    persistDismissedVersion("1.0.8", storage);
    persistDismissedVersion(null, storage);
    expect(readDismissedVersion(storage)).toBeNull();
  });

  it("returns null when storage is unavailable", () => {
    const throwing = {
      getItem: () => {
        throw new Error("blocked");
      },
    };
    expect(readDismissedVersion(throwing)).toBeNull();
  });

  it("does not throw when persisting into unavailable storage", () => {
    const throwing = {
      getItem: () => null,
      setItem: () => {
        throw new Error("blocked");
      },
      removeItem: () => {
        throw new Error("blocked");
      },
    };
    expect(() => persistDismissedVersion("1.0.8", throwing)).not.toThrow();
  });
});

describe("release notes summarization", () => {
  it("extracts bullet lines and trims markdown markers", () => {
    const notes = "## What's Changed\n- Improved application stability\n* New features\n- Bug fixes";
    expect(summarizeReleaseNotes(notes, 3)).toEqual([
      "Improved application stability",
      "New features",
      "Bug fixes",
    ]);
  });

  it("caps the summary length", () => {
    const notes = "- a\n- b\n- c\n- d\n- e";
    expect(summarizeReleaseNotes(notes, 3)).toHaveLength(3);
  });

  it("returns an empty summary for missing notes", () => {
    expect(summarizeReleaseNotes(undefined)).toEqual([]);
    expect(summarizeReleaseNotes("")).toEqual([]);
  });

  it("strips HTML tags and entities from electron-updater style notes", () => {
    const notes = "<h2>[1.0.7] - 2026-11-26</h2>\n<ul>\n<li><strong>Stability fixes</strong> for `playback`</li>\n<li>Tom &amp; Jerry trailers</li>";
    expect(summarizeReleaseNotes(notes, 3)).toEqual([
      "Stability fixes for playback",
      "Tom & Jerry trailers",
    ]);
  });

  it("skips version-date headings in markdown notes", () => {
    const notes = "## [1.1.0] - 2026-12-02\n- Real feature line";
    expect(summarizeReleaseNotes(notes, 3)).toEqual(["Real feature line"]);
  });
});

describe("release date formatting", () => {
  it("formats an ISO release date", () => {
    const out = formatReleaseDate("2026-12-01T10:00:00Z");
    expect(out).toBeTruthy();
    expect(out).toMatch(/\d{4}/);
  });

  it("returns null for missing or invalid dates", () => {
    expect(formatReleaseDate(undefined)).toBeNull();
    expect(formatReleaseDate("not-a-date")).toBeNull();
  });
});

describe("visibility helper agreement", () => {
  it("keeps shouldShowUpdateNotice consistent with isUpdateNoticeVisible", () => {
    const statuses: UpdateStatus["status"][] = [
      "idle",
      "checking",
      "available",
      "not-available",
      "downloading",
      "verifying",
      "downloaded",
      "ready_to_install",
      "error",
    ];
    for (const s of statuses) {
      const status: UpdateStatus = { status: s };
      expect(shouldShowUpdateNotice(status, null)).toBe(isUpdateNoticeVisible(status));
    }
  });
});
