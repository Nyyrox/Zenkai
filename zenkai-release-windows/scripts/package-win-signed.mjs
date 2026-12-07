#!/usr/bin/env node

/**
 * Packages and verifies Windows Authenticode code signing for Zenkai Desktop.
 *
 * Supports real CA / cloud signing credentials only (never self-signed certificates):
 *   1) Microsoft Azure Trusted Signing:
 *        AZURE_TENANT_ID, AZURE_CLIENT_ID, AZURE_CLIENT_SECRET,
 *        AZURE_SIGN_ENDPOINT, AZURE_SIGN_ACCOUNT, AZURE_SIGN_PROFILE, AZURE_SIGN_PUBLISHER
 *   2) OV / EV Authenticode PFX certificate:
 *        CSC_LINK (or WIN_CSC_LINK), CSC_KEY_PASSWORD (or WIN_CSC_KEY_PASSWORD)
 *   3) Windows Certificate Store / Hardware Token:
 *        WIN_CSC_SHA1 or CSC_NAME
 */

import { spawnSync } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, "..");

const args = new Set(process.argv.slice(2));
const requireSigned = args.has("--require-signed");
const verifyOnly = args.has("--verify-only");
const zipOnly = args.has("--zip-only");

function detectSigningMode(env = process.env) {
  const azureKeys = [
    "AZURE_TENANT_ID",
    "AZURE_CLIENT_ID",
    "AZURE_CLIENT_SECRET",
    "AZURE_SIGN_ENDPOINT",
    "AZURE_SIGN_ACCOUNT",
    "AZURE_SIGN_PROFILE",
    "AZURE_SIGN_PUBLISHER",
  ];
  const hasAnyAzure = azureKeys.some((k) => Boolean(env[k]?.trim()));
  const missingAzure = azureKeys.filter((k) => !env[k]?.trim());

  if (hasAnyAzure && missingAzure.length > 0) {
    return {
      mode: "incomplete-azure",
      missingAzure,
    };
  }
  if (hasAnyAzure && missingAzure.length === 0) {
    return {
      mode: "azure-trusted-signing",
      azure: {
        endpoint: env.AZURE_SIGN_ENDPOINT.trim(),
        codeSigningAccountName: env.AZURE_SIGN_ACCOUNT.trim(),
        certificateProfileName: env.AZURE_SIGN_PROFILE.trim(),
        publisherName: env.AZURE_SIGN_PUBLISHER.trim(),
      },
    };
  }

  const cscLink = (env.WIN_CSC_LINK || env.CSC_LINK || "").trim();
  const cscPass = (env.WIN_CSC_KEY_PASSWORD || env.CSC_KEY_PASSWORD || "").trim();
  if (cscLink) {
    if (!cscPass) {
      return { mode: "incomplete-pfx" };
    }
    return { mode: "pfx" };
  }

  const sha1 = (env.WIN_CSC_SHA1 || "").trim();
  const storeName = (env.CSC_NAME || "").trim();
  if (sha1 || storeName) {
    return { mode: "store", sha1, storeName };
  }

  return { mode: "none" };
}

function verifyWindowsSignatures() {
  if (process.platform !== "win32") {
    console.log("Skipping Authenticode check (non-Windows host).");
    return true;
  }

  const candidates = [];
  const unpackedDir = path.join(rootDir, "release", "win-unpacked");
  const unpackedExe = path.join(unpackedDir, "Zenkai.exe");
  if (fs.existsSync(unpackedExe)) candidates.push(unpackedExe);

  if (fs.existsSync(unpackedDir)) {
    for (const entry of fs.readdirSync(unpackedDir)) {
      const lower = entry.toLowerCase();
      if (lower.endsWith(".dll") || lower.endsWith(".node")) {
        candidates.push(path.join(unpackedDir, entry));
      }
    }
  }

  const releaseDir = path.join(rootDir, "release");
  if (fs.existsSync(releaseDir)) {
    for (const entry of fs.readdirSync(releaseDir)) {
      if (entry.toLowerCase().endsWith(".exe")) {
        candidates.push(path.join(releaseDir, entry));
      }
    }
  }

  if (candidates.length === 0) {
    console.error("No Windows .exe artifacts found under release/ to verify.");
    return false;
  }

  const psScript = [
    "$ErrorActionPreference = 'Stop'",
    "$paths = $env:ZENKAI_VERIFY_PATHS | ConvertFrom-Json",
    "$results = foreach ($p in @($paths)) {",
    "  $sig = Get-AuthenticodeSignature -FilePath $p",
    "  [PSCustomObject]@{",
    "    Path = $p",
    "    Status = $sig.Status.ToString()",
    "    StatusMessage = $sig.StatusMessage",
    "    Subject = if ($sig.SignerCertificate) { $sig.SignerCertificate.Subject } else { $null }",
    "    Issuer = if ($sig.SignerCertificate) { $sig.SignerCertificate.Issuer } else { $null }",
    "    Timestamper = if ($sig.TimeStamperCertificate) { $sig.TimeStamperCertificate.Subject } else { $null }",
    "  }",
    "}",
    "@($results) | ConvertTo-Json -Compress",
  ].join("\n");

  const encoded = Buffer.from(psScript, "utf16le").toString("base64");
  const res = spawnSync(
    "powershell.exe",
    ["-NoProfile", "-EncodedCommand", encoded],
    {
      cwd: rootDir,
      encoding: "utf8",
      env: { ...process.env, ZENKAI_VERIFY_PATHS: JSON.stringify(candidates) },
    },
  );

  if (res.status !== 0) {
    console.error("Failed to inspect Authenticode signature:", res.stderr || res.stdout);
    return false;
  }

  const parsedRaw = JSON.parse(res.stdout.trim());
  const rows = Array.isArray(parsedRaw) ? parsedRaw : [parsedRaw];
  let allValid = true;
  for (const row of rows) {
    console.log(
      `[Authenticode] ${path.relative(rootDir, row.Path)} -> Status=${row.Status}` +
        (row.Subject ? ` | Subject=${row.Subject}` : "") +
        (row.Issuer ? ` | Issuer=${row.Issuer}` : ""),
    );
    if (row.Status !== "Valid") {
      console.error(`  Detail: ${row.StatusMessage}`);
      allValid = false;
    }
  }
  return allValid;
}

function printSigningInstructions() {
  console.error(
    [
      "",
      "No real CA or Azure Trusted Signing credentials found in environment.",
      "Windows 11 Smart App Control blocks unsigned executables and rejects self-signed certificates.",
      "",
      "Configure ONE of the following before packaging signed builds:",
      "  1. Microsoft Azure Trusted Signing (recommended for Windows 11 / Smart App Control):",
      "     AZURE_TENANT_ID, AZURE_CLIENT_ID, AZURE_CLIENT_SECRET,",
      "     AZURE_SIGN_ENDPOINT, AZURE_SIGN_ACCOUNT, AZURE_SIGN_PROFILE, AZURE_SIGN_PUBLISHER",
      "  2. Commercial OV / EV Authenticode Certificate (.pfx):",
      "     CSC_LINK=<path-or-base64-pfx>  CSC_KEY_PASSWORD=<password>",
      "  3. Windows Certificate Store / Hardware Token:",
      "     CSC_NAME=<subject-name>  or  WIN_CSC_SHA1=<thumbprint>",
      "",
    ].join("\n"),
  );
}

if (verifyOnly) {
  const ok = verifyWindowsSignatures();
  process.exit(ok ? 0 : 1);
}

const signing = detectSigningMode();
if (signing.mode === "incomplete-azure") {
  console.error(
    `Incomplete Azure Trusted Signing configuration. Missing: ${signing.missingAzure.join(", ")}`,
  );
  process.exit(1);
}
if (signing.mode === "incomplete-pfx") {
  console.error("CSC_LINK / WIN_CSC_LINK is set without CSC_KEY_PASSWORD / WIN_CSC_KEY_PASSWORD.");
  process.exit(1);
}
if (signing.mode === "none" && requireSigned) {
  printSigningInstructions();
  process.exit(1);
}

const builderCli = path.join(rootDir, "node_modules", "electron-builder", "cli.js");
const electronPkg = JSON.parse(
  fs.readFileSync(path.join(rootDir, "node_modules", "electron", "package.json"), "utf8"),
);
const electronDist = path.join(rootDir, "node_modules", "electron", "dist");
const builderArgs = [builderCli, ...(zipOnly ? ["--win", "zip"] : ["--win"]), "-p", "never"];

if (fs.existsSync(electronDist)) {
  builderArgs.push(
    `--config.electronDist=${electronDist}`,
    `--config.electronVersion=${electronPkg.version}`,
  );
}

let tempConfigPath = null;
try {
  if (signing.mode === "azure-trusted-signing") {
    tempConfigPath = path.join(os.tmpdir(), `zenkai-azure-sign-${process.pid}.json`);
    const configOverride = {
      extends: path.join(rootDir, "electron-builder.yml"),
      win: {
        signtoolOptions: null,
        azureSignOptions: {
          endpoint: signing.azure.endpoint,
          codeSigningAccountName: signing.azure.codeSigningAccountName,
          certificateProfileName: signing.azure.certificateProfileName,
          publisherName: signing.azure.publisherName,
          fileDigest: "SHA256",
          timestampRfc3161: "http://timestamp.acs.microsoft.com",
          timestampDigest: "SHA256",
        },
      },
    };
    fs.writeFileSync(tempConfigPath, JSON.stringify(configOverride, null, 2));
    builderArgs.push("--config", tempConfigPath);
    console.log("Packaging Windows build with Microsoft Azure Trusted Signing...");
  } else if (signing.mode === "store" && signing.sha1) {
    builderArgs.push(`--config.win.signtoolOptions.certificateSha1=${signing.sha1}`);
    console.log("Packaging Windows build with Windows Certificate Store (SHA1)...");
  } else if (signing.mode === "pfx" || signing.mode === "store") {
    console.log("Packaging Windows build with Authenticode certificate...");
  } else {
    console.log("Packaging unsigned Windows build (no signing credentials configured)...");
    builderArgs.push("--config.win.signExecutable=false");
  }

  const run = spawnSync(process.execPath, builderArgs, {
    cwd: rootDir,
    stdio: "inherit",
    env: process.env,
  });

  if (run.status !== 0) {
    process.exit(run.status ?? 1);
  }
} finally {
  if (tempConfigPath && fs.existsSync(tempConfigPath)) {
    fs.unlinkSync(tempConfigPath);
  }
}

if (signing.mode !== "none") {
  const verified = verifyWindowsSignatures();
  if (!verified) {
    process.exit(1);
  }
}
