import { describe, expect, it } from "vitest";
// @ts-expect-error ESM helper script without declaration file
import { buildChangeReport, checkUpstreamSync, validateManifest } from "../../scripts/check-upstream-sync.mjs";

const BASE_MANIFEST = {
  upstream_repository: "https://github.com/nyyrox2/Zenkai",
  upstream_branch: "main",
  last_synchronized_commit: "376c1bd",
  features: [
    {
      feature_id: "UPSTREAM-PLAYER-01",
      title: "CinePlayer Native Audio Tracks",
      files_affected: ["src/renderer/src/components/CinePlayer.tsx"],
    },
  ],
};

function mockJsonResponse(body: unknown, status = 200, headers: Record<string, string> = {}) {
  const hdrs = new Map(Object.entries(headers).map(([k, v]) => [k.toLowerCase(), String(v)]));
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: { get: (k: string) => hdrs.get(k.toLowerCase()) ?? null },
    async json() {
      return body;
    },
  };
}

describe("Upstream Sync Detector (scripts/check-upstream-sync.mjs)", () => {
  it("1. reports up_to_date when upstream HEAD matches synced commit", async () => {
    const fetchImpl = async (url: string) => {
      if (url.endsWith("/repos/nyyrox2/Zenkai")) {
        return mockJsonResponse({ full_name: "nyyrox2/Zenkai", default_branch: "main" });
      }
      if (url.includes("/commits/main")) {
        return mockJsonResponse({
          sha: "376c1bd000000000000000000000000000000000",
          commit: { author: { date: "2026-12-01T06:11:18Z" }, message: "Add files via upload" },
        });
      }
      throw new Error(`Unexpected URL: ${url}`);
    };

    const res = await checkUpstreamSync({ manifestData: BASE_MANIFEST, fetchImpl });
    expect(res.status).toBe("up_to_date");
    expect(res.remoteSha).toBe("376c1bd");
    expect(res.warnings).toEqual([]);
  });

  it("2. detects drift, affected desktop features, breaking changes, and dependency updates", async () => {
    const fetchImpl = async (url: string) => {
      if (url.endsWith("/repos/nyyrox2/Zenkai")) {
        return mockJsonResponse({ full_name: "nyyrox2/Zenkai", default_branch: "main" });
      }
      if (url.includes("/commits/main")) {
        return mockJsonResponse({
          sha: "abc1234000000000000000000000000000000000",
          commit: { author: { date: "2026-12-03T10:00:00Z" }, message: "feat!: update player deps" },
        });
      }
      if (url.includes("/compare/376c1bd...abc1234")) {
        return mockJsonResponse({
          ahead_by: 1,
          commits: [{ sha: "abc1234000", commit: { message: "feat!: update player deps\n\nBREAKING CHANGE: audio api" } }],
          files: [
            { filename: "src/components/CinePlayer.tsx", status: "modified", additions: 12, deletions: 4 },
            { filename: "package.json", status: "modified", additions: 1, deletions: 1 },
          ],
        });
      }
      throw new Error(`Unexpected URL: ${url}`);
    };

    const res = await checkUpstreamSync({ manifestData: BASE_MANIFEST, fetchImpl });
    expect(res.status).toBe("drift_detected");
    expect(res.aheadBy).toBe(1);
    expect(res.breakingChanges.length).toBe(1);
    expect(res.dependencyChanges).toEqual(["package.json"]);
    expect(res.affectedFeatures.some((f: string) => f.includes("UPSTREAM-PLAYER-01"))).toBe(true);

    const report = buildChangeReport(res);
    expect(report).toContain("Controlled Integration Proposal");
    expect(report).toContain("Do NOT auto-merge");
  });

  it("3. handles upstream unavailable / network failure cleanly", async () => {
    const fetchImpl = async () => {
      throw new Error("ECONNREFUSED");
    };
    const res = await checkUpstreamSync({ manifestData: BASE_MANIFEST, fetchImpl });
    expect(res.status).toBe("network_error");
    expect(res.error).toContain("ECONNREFUSED");
  });

  it("4. rejects invalid manifest (missing fields or empty/short SHA)", async () => {
    expect(() => validateManifest(null)).toThrow(/JSON object/);
    expect(() => validateManifest({ ...BASE_MANIFEST, last_synchronized_commit: "" })).toThrow(/7-40 char hex SHA/);
    const res = await checkUpstreamSync({ manifestData: { ...BASE_MANIFEST, upstream_repository: "http://evil.local" } });
    expect(res.status).toBe("invalid_manifest");
  });

  it("5. rejects invalid repository or commit JSON response", async () => {
    const fetchImpl = async () => mockJsonResponse({ unexpected: true });
    const res = await checkUpstreamSync({ manifestData: BASE_MANIFEST, fetchImpl });
    expect(res.status).toBe("invalid_response");
    expect(res.error).toContain("full_name");
  });

  it("6. reports missing commit when /compare returns 404 (force-push / rewrite)", async () => {
    const fetchImpl = async (url: string) => {
      if (url.endsWith("/repos/nyyrox2/Zenkai")) {
        return mockJsonResponse({ full_name: "nyyrox2/Zenkai", default_branch: "main" });
      }
      if (url.includes("/commits/main")) {
        return mockJsonResponse({
          sha: "def5678000000000000000000000000000000000",
          commit: { author: { date: "2026-12-03T10:00:00Z" }, message: "rewritten" },
        });
      }
      return mockJsonResponse({ message: "Not Found" }, 404);
    };

    const res = await checkUpstreamSync({ manifestData: BASE_MANIFEST, fetchImpl });
    expect(res.status).toBe("missing_commit");
    expect(res.error).toContain("376c1bd");
  });

  it("7. detects GitHub API rate limiting (403 with x-ratelimit-remaining: 0)", async () => {
    const fetchImpl = async () =>
      mockJsonResponse({ message: "API rate limit exceeded" }, 403, {
        "x-ratelimit-remaining": "0",
        "x-ratelimit-reset": "1796300000",
      });

    const res = await checkUpstreamSync({ manifestData: BASE_MANIFEST, fetchImpl });
    expect(res.status).toBe("rate_limited");
    expect(res.error).toContain("rate limit exceeded");
  });

  it("8. warns on unexpected default branch change or repository rename", async () => {
    const fetchImpl = async (url: string) => {
      if (url.endsWith("/repos/nyyrox2/Zenkai")) {
        return mockJsonResponse({ full_name: "nyyrox2/Zenkai-Web", default_branch: "production" });
      }
      if (url.includes("/commits/main")) {
        return mockJsonResponse({
          sha: "376c1bd000000000000000000000000000000000",
          commit: { author: { date: "2026-12-01T06:11:18Z" }, message: "Add files via upload" },
        });
      }
      throw new Error(`Unexpected URL: ${url}`);
    };

    const res = await checkUpstreamSync({ manifestData: BASE_MANIFEST, fetchImpl });
    expect(res.status).toBe("branch_or_repo_changed");
    expect(res.warnings).toHaveLength(2);
    expect(res.warnings[0]).toContain("renamed");
    expect(res.warnings[1]).toContain("default branch changed");
  });
});
