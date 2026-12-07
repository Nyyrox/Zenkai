# Zenkai Desktop — CI/CD Architecture

## 1. Workflow Dependency Map

| Workflow | Trigger | Permissions | Purpose |
|---|---|---|---|
| `ci.yml` | `push` / `pull_request` (`main`) | `contents: read` | Linux & Windows Gate A–D checks (`typecheck`, `lint`, secret scan, zero-mock, `vitest`, `electron-vite build`, 9 software/UI Playwright specs + failure diagnostics). |
| `qa-main.yml` | `push` (`main`) | `contents: read` | `pnpm qa:all` (`scripts/qa-runner.mjs`) + cross-platform Windows/macOS typecheck & unit validation. |
| `qa-pr.yml` | `pull_request` (`main`) | `contents: read` | Fast PR validation (`qa:electron` + static checks). |
| `qa-nightly.yml` | `schedule` / `workflow_dispatch` | `contents: read` | Nightly deep regression (`qa:all`). |
| `qa-release.yml` | `workflow_dispatch` | `contents: read` | Pre-release QA gate validation. |
| `upstream-sync.yml` | `schedule` / `workflow_dispatch` | `contents: read` | Runs `scripts/check-upstream-sync.mjs` against `nyyrox2/Zenkai` (`sync-manifest.json`), generates controlled change proposal artifact. |
| `windows-acceptance.yml` | `workflow_dispatch` / `workflow_call` | `contents: read` | Validates Windows NSIS packaging (`latest.yml`, Setup `.exe`). |
| `release.yml` | `push` tag `v*` / `workflow_dispatch` | `contents: read` (top-level), `contents: write` (`publish-release` only) | `determine-version` → `build-linux` & `build-windows` → `verify-artifacts` → `publish-release` + post-publish HTTP check. |

## 2. Security & Cost Controls
- Least-privilege `contents: read` on all CI, QA, sync, and build jobs; `contents: write` is isolated strictly to `publish-release` in `.github/workflows/release.yml`.
- Concurrency groups prevent duplicate/racing PR and release runs.
- `pnpm` store caching is enabled across Linux and Windows runners; zero paid APIs or external signing services are required.
