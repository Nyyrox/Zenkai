#!/usr/bin/env node
/**
 * Zenkai Desktop — Upstream Web Synchronization Detector & Proposal Generator
 *
 * Compares the synchronized commit recorded in docs/upstream/sync-manifest.json
 * against the live state of the canonical upstream web repository (nyyrox2/Zenkai).
 *
 * This tool is read-only against Git and never auto-merges or auto-releases.
 */

import fs from "node:fs";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const rootDir = path.resolve(__dirname, "..");
const defaultManifestPath = path.join(rootDir, "docs/upstream/sync-manifest.json");

const SHA_RE = /^[0-9a-f]{7,40}$/i;
const GH_REPO_RE = /^https:\/\/github\.com\/([A-Za-z0-9_.-]+\/[A-Za-z0-9_.-]+?)(?:\.git)?\/?$/;

const FEATURE_HEURISTICS = [
  { pattern: /CinePlayer|upscale|subtitles|servers/i, feature: "CinePlayer & Anime4K WebGPU / Playback" },
  { pattern: /WatchPage|PartyChatPanel|WatchTogether|webrtc|iceServers|microphone/i, feature: "Watch Party & WebRTC Voice" },
  { pattern: /MovieWatchPage|providers|moviebox|tmdb|movies/i, feature: "Movies & Regional Providers" },
  { pattern: /CommunityPage|ChatMedia|ChatMenu|supabase/i, feature: "Community Chat, Replies & Reactions" },
  { pattern: /Ascension|ProfileCustomizer|PublicProfileCard/i, feature: "Ascension Quests & Profile Customization" },
  { pattern: /Manga|Novel|reading/i, feature: "Manga & Novel Readers / Offline Cache" },
  { pattern: /server\/|handler\.js|ssrf\.js/i, feature: "Local Streaming Proxy & SSRF Protection" },
];

export function validateManifest(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) {
    throw new Error("Invalid manifest: expected JSON object");
  }
  if (typeof raw.upstream_repository !== "string") {
    throw new Error("Invalid manifest: missing upstream_repository");
  }
  const repoMatch = raw.upstream_repository.match(GH_REPO_RE);
  if (!repoMatch) {
    throw new Error(`Invalid manifest: malformed GitHub URL "${raw.upstream_repository}"`);
  }
  if (typeof raw.upstream_branch !== "string" || !raw.upstream_branch.trim()) {
    throw new Error("Invalid manifest: missing upstream_branch");
  }
  if (typeof raw.last_synchronized_commit !== "string" || !SHA_RE.test(raw.last_synchronized_commit.trim())) {
    throw new Error("Invalid manifest: last_synchronized_commit must be a 7-40 char hex SHA");
  }
  if (!Array.isArray(raw.features)) {
    throw new Error("Invalid manifest: features must be an array");
  }
  return {
    ...raw,
    repoSlug: repoMatch[1],
    upstream_branch: raw.upstream_branch.trim(),
    last_synchronized_commit: raw.last_synchronized_commit.trim().toLowerCase(),
  };
}

function isRateLimited(res) {
  if (!res) return false;
  if (res.status === 429) return true;
  if (res.status === 403) {
    const remaining = res.headers?.get?.("x-ratelimit-remaining");
    if (remaining === "0") return true;
  }
  return false;
}

function formatRateLimitError(res, context) {
  const reset = res.headers?.get?.("x-ratelimit-reset");
  const resetIso = reset && /^\d+$/.test(reset) ? new Date(Number(reset) * 1000).toISOString() : "unknown";
  return `GitHub API rate limit exceeded during ${context} (HTTP ${res.status}, resets at ${resetIso})`;
}

async function fetchJson(fetchImpl, url, context) {
  let res;
  try {
    res = await fetchImpl(url, {
      headers: {
        Accept: "application/vnd.github+json",
        "User-Agent": "Zenkai-Desktop-Sync-Checker",
      },
      signal: globalThis.AbortSignal.timeout(10000),
    });
  } catch (err) {
    return { ok: false, kind: "network_error", error: `Network failure during ${context}: ${err?.message || String(err)}` };
  }

  if (isRateLimited(res)) {
    return { ok: false, kind: "rate_limited", status: res.status, error: formatRateLimitError(res, context) };
  }
  if (!res.ok) {
    return { ok: false, kind: "http_error", status: res.status, error: `HTTP ${res.status} during ${context}` };
  }

  try {
    const data = await res.json();
    if (!data || typeof data !== "object") {
      return { ok: false, kind: "invalid_response", error: `Invalid JSON payload during ${context}` };
    }
    return { ok: true, data };
  } catch (err) {
    return { ok: false, kind: "invalid_response", error: `Malformed JSON during ${context}: ${err?.message || String(err)}` };
  }
}

export function mapAffectedFeatures(changedFiles, manifestFeatures = []) {
  const affected = new Set();
  for (const file of changedFiles) {
    const filename = typeof file === "string" ? file : file?.filename || "";
    if (!filename) continue;
    for (const feat of manifestFeatures) {
      for (const tracked of feat.files_affected || []) {
        const base = tracked.replace(/\*.*$/, "").replace(/^src\/renderer\//, "");
        if (base && filename.includes(base)) {
          affected.add(`${feat.feature_id}: ${feat.title}`);
        }
      }
    }
    for (const h of FEATURE_HEURISTICS) {
      if (h.pattern.test(filename)) {
        affected.add(h.feature);
      }
    }
  }
  return [...affected];
}

export function buildChangeReport(result) {
  const lines = [
    "# Upstream Synchronization Report & Integration Proposal",
    "",
    `- **Upstream Repository**: \`${result.repoSlug}\` (branch \`${result.branch}\`)`,
    `- **Synced Baseline**: \`${result.syncedSha}\``,
    `- **Remote HEAD**: \`${result.remoteSha || "unknown"}\``,
    `- **Status**: \`${result.status}\``,
  ];

  if (result.warnings?.length) {
    lines.push("", "## Warnings");
    for (const w of result.warnings) lines.push(`- ${w}`);
  }

  if (result.status === "drift_detected") {
    lines.push(
      "",
      `## Upstream Commits (${result.aheadBy ?? result.commits?.length ?? "?"} ahead)`,
    );
    for (const c of result.commits || []) {
      lines.push(`- \`${c.sha}\` — ${c.message}`);
    }

    if (result.breakingChanges?.length) {
      lines.push("", "## Breaking / Major Change Signals");
      for (const b of result.breakingChanges) lines.push(`- ${b}`);
    }

    if (result.dependencyChanges?.length) {
      lines.push("", "## Dependency Manifest Modifications");
      for (const d of result.dependencyChanges) lines.push(`- \`${d}\``);
    }

    if (result.affectedFeatures?.length) {
      lines.push("", "## Potentially Affected Desktop Features");
      for (const f of result.affectedFeatures) lines.push(`- ${f}`);
    }

    if (result.changedFiles?.length) {
      lines.push("", `## Changed Files (${result.changedFiles.length})`);
      for (const f of result.changedFiles.slice(0, 40)) {
        lines.push(`- \`${f.filename}\` (${f.status}, +${f.additions}/-${f.deletions})`);
      }
    }

    lines.push(
      "",
      "## Controlled Integration Proposal",
      "1. **Do NOT auto-merge** upstream commits into `main` or auto-publish a release.",
      "2. Classify each changed file using compatibility categories **A–E** in `docs/upstream/FEATURE-PARITY.md`.",
      "3. Preserve Electron IPC, preload isolation, SSRF DNS guards, Anime4K WebGPU, and native downloads.",
      "4. Port eligible features in scoped batches, add unit/integration tests, and update `docs/upstream/sync-manifest.json`.",
    );
  }

  return lines.join("\n") + "\n";
}

export async function checkUpstreamSync({
  manifestPath = defaultManifestPath,
  manifestData = null,
  fetchImpl = globalThis.fetch,
} = {}) {
  let parsedManifest;
  try {
    const raw = manifestData ?? JSON.parse(fs.readFileSync(manifestPath, "utf8"));
    parsedManifest = validateManifest(raw);
  } catch (err) {
    return { status: "invalid_manifest", error: err?.message || String(err), warnings: [] };
  }

  const { repoSlug, upstream_branch: branch, last_synchronized_commit: syncedSha } = parsedManifest;
  const warnings = [];

  // 1. Verify repository identity, rename redirects, and default branch
  const repoRes = await fetchJson(fetchImpl, `https://api.github.com/repos/${repoSlug}`, "repository lookup");
  if (!repoRes.ok) {
    return { status: repoRes.kind, repoSlug, branch, syncedSha, error: repoRes.error, warnings };
  }
  const repoInfo = repoRes.data;
  if (typeof repoInfo.full_name !== "string" || typeof repoInfo.default_branch !== "string") {
    return {
      status: "invalid_response",
      repoSlug,
      branch,
      syncedSha,
      error: "Invalid repository response: missing full_name or default_branch",
      warnings,
    };
  }
  if (repoInfo.full_name.toLowerCase() !== repoSlug.toLowerCase()) {
    warnings.push(`Upstream repository renamed/redirected from '${repoSlug}' to '${repoInfo.full_name}'.`);
  }
  if (repoInfo.default_branch !== branch) {
    warnings.push(`Upstream default branch changed from '${branch}' to '${repoInfo.default_branch}'.`);
  }

  // 2. Fetch target branch HEAD commit
  const headRes = await fetchJson(
    fetchImpl,
    `https://api.github.com/repos/${repoSlug}/commits/${encodeURIComponent(branch)}`,
    `branch '${branch}' HEAD lookup`,
  );
  if (!headRes.ok) {
    return { status: headRes.kind, repoSlug, branch, syncedSha, error: headRes.error, warnings };
  }
  const remoteFull = typeof headRes.data.sha === "string" ? headRes.data.sha.trim().toLowerCase() : "";
  if (!SHA_RE.test(remoteFull)) {
    return {
      status: "invalid_response",
      repoSlug,
      branch,
      syncedSha,
      error: "Invalid commit response: missing or malformed sha",
      warnings,
    };
  }

  const remoteSha = remoteFull.slice(0, 7);
  const remoteDate = headRes.data.commit?.author?.date || "unknown";
  const remoteMessage = String(headRes.data.commit?.message || "").split("\n")[0];

  if (remoteFull.startsWith(syncedSha) || syncedSha.startsWith(remoteFull)) {
    return {
      status: warnings.length > 0 ? "branch_or_repo_changed" : "up_to_date",
      repoSlug,
      branch,
      syncedSha,
      remoteSha,
      remoteFull,
      remoteDate,
      remoteMessage,
      warnings,
    };
  }

  // 3. Compare commit range
  const cmpRes = await fetchJson(
    fetchImpl,
    `https://api.github.com/repos/${repoSlug}/compare/${syncedSha}...${remoteSha}`,
    `commit compare ${syncedSha}...${remoteSha}`,
  );
  if (!cmpRes.ok) {
    if (cmpRes.status === 404) {
      return {
        status: "missing_commit",
        repoSlug,
        branch,
        syncedSha,
        remoteSha,
        remoteFull,
        error: `Synchronized commit '${syncedSha}' not found in '${repoSlug}' (possible force-push or history rewrite).`,
        warnings,
      };
    }
    return { status: cmpRes.kind, repoSlug, branch, syncedSha, remoteSha, error: cmpRes.error, warnings };
  }

  const commits = (cmpRes.data.commits || []).map((c) => ({
    sha: String(c.sha || "").slice(0, 7),
    message: String(c.commit?.message || "").split("\n")[0],
    fullMessage: String(c.commit?.message || ""),
  }));
  const changedFiles = (cmpRes.data.files || []).map((f) => ({
    filename: String(f.filename || ""),
    status: String(f.status || "modified"),
    additions: Number(f.additions || 0),
    deletions: Number(f.deletions || 0),
  }));

  const breakingChanges = commits
    .filter((c) => /BREAKING CHANGE|^[a-z]+(\([^)]+\))?!:/i.test(c.fullMessage))
    .map((c) => `${c.sha}: ${c.message}`);
  const dependencyChanges = changedFiles
    .filter((f) => /(^|\/)(package\.json|package-lock\.json|pnpm-lock\.yaml)$/i.test(f.filename))
    .map((f) => f.filename);
  const affectedFeatures = mapAffectedFeatures(changedFiles, parsedManifest.features);

  return {
    status: "drift_detected",
    repoSlug,
    branch,
    syncedSha,
    remoteSha,
    remoteFull,
    remoteDate,
    remoteMessage,
    aheadBy: cmpRes.data.ahead_by ?? commits.length,
    commits,
    changedFiles,
    breakingChanges,
    dependencyChanges,
    affectedFeatures,
    warnings,
  };
}

async function main() {
  const failOnDrift = process.argv.includes("--fail-on-drift");
  const reportIdx = process.argv.indexOf("--report-file");
  const reportFile = reportIdx >= 0 ? process.argv[reportIdx + 1] : null;

  const result = await checkUpstreamSync();
  console.log("=== Zenkai Desktop: Upstream Sync Check ===");
  if (result.repoSlug) console.log(`Upstream repo : ${result.repoSlug} (${result.branch})`);
  if (result.syncedSha) console.log(`Synced commit : ${result.syncedSha}`);
  if (result.remoteSha) console.log(`Remote HEAD   : ${result.remoteSha} (${result.remoteDate || ""}) — ${result.remoteMessage || ""}`);
  for (const w of result.warnings || []) console.warn(`WARN: ${w}`);

  if (result.status === "up_to_date") {
    console.log("STATUS: UP TO DATE — Desktop sync manifest matches upstream HEAD.");
  } else if (result.status === "branch_or_repo_changed") {
    console.log("STATUS: UP TO DATE (WITH REPO/BRANCH WARNINGS).");
  } else if (result.status === "drift_detected") {
    console.log(`STATUS: DRIFT DETECTED — ${result.aheadBy} commit(s) ahead on upstream.`);
    if (result.affectedFeatures?.length) {
      console.log(`Affected Desktop areas: ${result.affectedFeatures.join("; ")}`);
    }
    if (failOnDrift) process.exitCode = 2;
  } else {
    console.error(`STATUS: ERROR (${result.status}) — ${result.error}`);
    process.exitCode = 1;
  }

  const reportMd = buildChangeReport(result);
  if (reportFile) {
    fs.writeFileSync(path.resolve(rootDir, reportFile), reportMd, "utf8");
  }
  if (process.env.GITHUB_STEP_SUMMARY) {
    fs.appendFileSync(process.env.GITHUB_STEP_SUMMARY, reportMd, "utf8");
  }
}

const isEntrypoint = process.argv[1] && import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href;
if (isEntrypoint) {
  main().catch((err) => {
    console.error("Upstream sync check error:", err);
    process.exitCode = 1;
  });
}
