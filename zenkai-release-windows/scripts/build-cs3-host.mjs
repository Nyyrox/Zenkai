#!/usr/bin/env node

/**
 * Builds the Zenkai Desktop CloudStream .cs3 JVM Host (`resources/cs3-runtime/zenkai-cs3-host.jar`)
 * and stages minimal runtime JAR dependencies (~13.5 MB total).
 */

import { spawnSync } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, "..");
const cs3HostDir = path.join(rootDir, "cs3-host");
const runtimeDir = path.join(rootDir, "resources", "cs3-runtime");
const libDir = path.join(runtimeDir, "lib");

function findJavaTool(toolName) {
  const ext = process.platform === "win32" ? ".exe" : "";
  const candidates = [];
  if (process.env.JAVA_HOME) candidates.push(path.join(process.env.JAVA_HOME, "bin", toolName + ext));
  if (process.env.JDK_HOME) candidates.push(path.join(process.env.JDK_HOME, "bin", toolName + ext));
  const home = os.homedir();
  for (const base of [
    path.join(home, ".jdks"),
    "C:\\Program Files\\Java",
    "C:\\Program Files\\Eclipse Adoptium",
    "C:\\Program Files\\Microsoft",
  ]) {
    if (fs.existsSync(base)) {
      for (const entry of fs.readdirSync(base)) {
        candidates.push(path.join(base, entry, "bin", toolName + ext));
      }
    }
  }
  for (const c of candidates) {
    if (fs.existsSync(c)) return c;
  }
  return toolName;
}

function collectFiles(dir, ext) {
  if (!fs.existsSync(dir)) return [];
  const out = [];
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, entry.name);
    if (entry.isDirectory()) out.push(...collectFiles(p, ext));
    else if (entry.name.toLowerCase().endsWith(ext)) out.push(p);
  }
  return out;
}

function findJarInTree(dir, regex) {
  if (!fs.existsSync(dir)) return null;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      const hit = findJarInTree(p, regex);
      if (hit) return hit;
    } else if (regex.test(entry.name) && !/-(sources|javadoc)\.jar$/i.test(entry.name)) {
      return p;
    }
  }
  return null;
}

function findGradleArtifact(groupDirName, regex) {
  const base = path.join(os.homedir(), ".gradle", "caches", "modules-2", "files-2.1");
  const target = path.join(base, groupDirName);
  return findJarInTree(target, regex);
}

const javaBin = findJavaTool("java");
const javacBin = findJavaTool("javac");
const jarBin = findJavaTool("jar");

fs.mkdirSync(libDir, { recursive: true });

// 1) Collect required JVM runtime JARs into resources/cs3-runtime/lib/
const gradleSpecs = [
  ["org.jetbrains.kotlin", /^kotlin-stdlib-2\.1\.0\.jar$/],
  ["org.jetbrains.kotlin", /^kotlin-reflect-2\.1\.0\.jar$/],
  ["org.jetbrains.kotlinx", /^kotlinx-coroutines-core-jvm-1\.10\.2\.jar$/],
  ["org.jetbrains.kotlinx", /^kotlinx-datetime-jvm-0\.6\.2\.jar$/],
  ["org.jetbrains.kotlinx", /^kotlinx-serialization-core-jvm-1\.8\.1\.jar$/],
  ["org.jetbrains.kotlinx", /^kotlinx-serialization-json-jvm-1\.8\.1\.jar$/],
  ["com.squareup.okhttp3", /^okhttp-4\.12\.0\.jar$/],
  ["com.squareup.okio", /^okio-jvm-3\.10\.2\.jar$/],
  ["org.jsoup", /^jsoup-1\.18\.3\.jar$/],
  ["com.fasterxml.jackson.core", /^jackson-annotations-2\.13\.1\.jar$/],
  ["com.fasterxml.jackson.core", /^jackson-core-2\.13\.1\.jar$/],
  ["com.fasterxml.jackson.core", /^jackson-databind-2\.13\.1\.jar$/],
  ["com.fasterxml.jackson.module", /^jackson-module-kotlin-2\.13\.1\.jar$/],
  ["com.google.code.gson", /^gson-2\.11\.0\.jar$/],
  ["org.json", /^json-20240303\.jar$/],
  ["org.mozilla", /^rhino-1\.8\.1\.jar$/],
  ["org.jetbrains", /^annotations-23\.0\.0\.jar$/],
];

for (const [group, regex] of gradleSpecs) {
  const existing = collectFiles(libDir, ".jar").find((p) => regex.test(path.basename(p)));
  if (existing) continue;
  const src = findGradleArtifact(group, regex);
  if (!src) {
    throw new Error(`Missing JVM dependency matching ${group} ${regex} in ~/.gradle/caches`);
  }
  fs.copyFileSync(src, path.join(libDir, path.basename(src)));
}

// 2) Copy minimal dex2jar translation JARs (~975 KB) if not already staged
const d2jRegexes = [
  /^d2j-base-cmd-v2\.4\.jar$/,
  /^dex-ir-v2\.4\.jar$/,
  /^dex-reader-api-v2\.4\.jar$/,
  /^dex-reader-v2\.4\.jar$/,
  /^dex-tools-v2\.4\.jar$/,
  /^dex-translator-v2\.4\.jar$/,
  /^asm-9\.5\.jar$/,
  /^asm-tree-9\.5\.jar$/,
  /^asm-commons-9\.5\.jar$/,
  /^asm-analysis-9\.5\.jar$/,
];
const d2jSearchRoots = [
  libDir,
  path.join(
    os.homedir(),
    ".gemini",
    "antigravity",
    "brain",
    "f00becd1-17f6-4432-88ed-000aa162d68d",
    "scratch",
    "cs3-proto",
    "d2j",
  ),
  path.join(os.tmpdir(), "zenkai-d2j-cache"),
];

const missingD2j = d2jRegexes.some(
  (r) => !collectFiles(libDir, ".jar").some((p) => r.test(path.basename(p))),
);
if (missingD2j) {
  for (const r of d2jRegexes) {
    let found = null;
    for (const root of d2jSearchRoots) {
      found = findJarInTree(root, r);
      if (found) break;
    }
    if (!found) {
      // Download dex-tools-v2.4.zip into temp cache once
      const cacheZip = path.join(os.tmpdir(), "zenkai-d2j-cache", "dex-tools-v2.4.zip");
      const cacheExt = path.join(os.tmpdir(), "zenkai-d2j-cache", "extracted");
      fs.mkdirSync(path.dirname(cacheZip), { recursive: true });
      if (!fs.existsSync(cacheExt)) {
        console.log("Downloading dex-tools-v2.4.zip...");
        const resp = await fetch("https://github.com/pxb1988/dex2jar/releases/download/v2.4/dex-tools-v2.4.zip");
        if (!resp.ok) throw new Error(`HTTP ${resp.status} downloading dex2jar`);
        const buf = Buffer.from(await resp.arrayBuffer());
        fs.writeFileSync(cacheZip, buf);
        spawnSync("powershell.exe", [
          "-NoProfile",
          "-Command",
          `Expand-Archive -Path '${cacheZip}' -DestinationPath '${cacheExt}' -Force`,
        ]);
      }
      found = findJarInTree(cacheExt, r);
    }
    if (!found) {
      throw new Error(`Missing dex2jar artifact matching ${r}`);
    }
    fs.copyFileSync(found, path.join(libDir, path.basename(found)));
  }
}

// 3) Locate Kotlin compiler embeddable
const kotlincJar =
  findGradleArtifact("org.jetbrains.kotlin", /^kotlin-compiler-embeddable-2\.1\.0\.jar$/) ||
  findGradleArtifact("org.jetbrains.kotlin", /^kotlin-compiler-embeddable-2\.1\.20\.jar$/);
if (!kotlincJar) {
  throw new Error("Could not find kotlin-compiler-embeddable JAR in ~/.gradle/caches");
}

const buildClassesDir = path.join(os.tmpdir(), `zenkai-cs3-classes-${process.pid}`);
fs.rmSync(buildClassesDir, { recursive: true, force: true });
fs.mkdirSync(buildClassesDir, { recursive: true });

try {
  const runtimeJars = collectFiles(libDir, ".jar");
  const cp = runtimeJars.join(path.delimiter);

  const javaSources = collectFiles(path.join(cs3HostDir, "src", "main", "java"), ".java");
  const kotlinSources = collectFiles(path.join(cs3HostDir, "src", "main", "kotlin"), ".kt");

  console.log(`Compiling ${javaSources.length} Java compat files...`);
  const javaArgsFile = path.join(buildClassesDir, "java-sources.txt");
  fs.writeFileSync(javaArgsFile, javaSources.map((s) => `"${s.replace(/\\/g, "/")}"`).join("\n"));
  const jc = spawnSync(
    javacBin,
    ["-source", "17", "-target", "17", "-cp", cp, "-d", buildClassesDir, `@${javaArgsFile}`],
    { encoding: "utf8" },
  );
  if (jc.status !== 0) {
    console.error(jc.stderr || jc.stdout);
    process.exit(jc.status ?? 1);
  }

  console.log(`Compiling ${kotlinSources.length} Kotlin CloudStream host files...`);
  const ktArgsFile = path.join(buildClassesDir, "kt-args.txt");
  const ktCp = [buildClassesDir, ...runtimeJars].join(path.delimiter);
  const troveJar = findGradleArtifact("org.jetbrains.intellij.deps", /^trove4j-.*\.jar$/);
  fs.writeFileSync(
    ktArgsFile,
    [
      "-no-stdlib",
      "-no-reflect",
      "-jvm-target",
      "17",
      "-cp",
      `"${ktCp.replace(/\\/g, "/")}"`,
      "-d",
      `"${buildClassesDir.replace(/\\/g, "/")}"`,
      ...kotlinSources.map((s) => `"${s.replace(/\\/g, "/")}"`),
    ].join("\n"),
  );
  const compilerClasspath = [
    kotlincJar,
    ...(troveJar ? [troveJar] : []),
    ...runtimeJars.filter((j) =>
      /^(kotlin-stdlib|kotlin-reflect|annotations|kotlinx-coroutines-core-jvm)-/i.test(
        path.basename(j),
      ),
    ),
  ].join(path.delimiter);
  const kc = spawnSync(
    javaBin,
    [
      "-Xmx1024m",
      "-cp",
      compilerClasspath,
      "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
      `@${ktArgsFile}`,
    ],
    { encoding: "utf8" },
  );
  if (kc.status !== 0) {
    console.error(kc.stderr || kc.stdout);
    process.exit(kc.status ?? 1);
  }

  // Copy cs3-host/src/main/resources (e.g. META-INF/services) into buildClassesDir
  const resourcesSrcDir = path.join(cs3HostDir, "src", "main", "resources");
  if (fs.existsSync(resourcesSrcDir)) {
    fs.cpSync(resourcesSrcDir, buildClassesDir, { recursive: true });
  }

  // Write MANIFEST.MF + pack zenkai-cs3-host.jar
  const outJar = path.join(runtimeDir, "zenkai-cs3-host.jar");
  const manifestPath = path.join(buildClassesDir, "MANIFEST.MF");
  fs.writeFileSync(manifestPath, "Manifest-Version: 1.0\nMain-Class: com.nyyrox.zenkai.cs3host.Cs3HostServer\n");
  fs.rmSync(javaArgsFile, { force: true });
  fs.rmSync(ktArgsFile, { force: true });

  const jarPack = spawnSync(
    jarBin,
    ["cfm", outJar, manifestPath, "-C", buildClassesDir, "."],
    { encoding: "utf8" },
  );
  if (jarPack.status !== 0) {
    console.error(jarPack.stderr || jarPack.stdout);
    process.exit(jarPack.status ?? 1);
  }

  console.log(`Built ${path.relative(rootDir, outJar)} (${(fs.statSync(outJar).size / 1024).toFixed(1)} KB)`);
} finally {
  fs.rmSync(buildClassesDir, { recursive: true, force: true });
}
