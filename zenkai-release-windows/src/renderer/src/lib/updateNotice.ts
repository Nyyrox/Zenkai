import type { IpcEvents } from '../../../shared/ipc-contract'

export type UpdateStatus = IpcEvents['updater:status']

const DISMISSAL_KEY = 'zenkai.update.dismissedVersion'

/**
 * The status payloads the popup renders. Checking/verifying/idle have no user-facing
 * content; rendering them used to leave an empty card on screen.
 */
export function isUpdateNoticeVisible(status: UpdateStatus): boolean {
  return (
    status.status === 'available' ||
    status.status === 'downloading' ||
    status.status === 'downloaded' ||
    status.status === 'error'
  )
}

/**
 * Whether the popup should be shown for this status, honouring a per-version
 * dismissal. Progress, downloaded and error states are never suppressed by a
 * dismissal: the user either initiated them or must learn about the failure.
 */
export function shouldShowUpdateNotice(
  status: UpdateStatus,
  dismissedVersion: string | null,
): boolean {
  if (!isUpdateNoticeVisible(status)) return false
  if (status.status === 'available') {
    return !status.version || status.version !== dismissedVersion
  }
  return true
}

export function readDismissedVersion(storage: Pick<Storage, 'getItem'>): string | null {
  try {
    return storage.getItem(DISMISSAL_KEY)
  } catch {
    return null
  }
}

export function persistDismissedVersion(
  version: string | null,
  storage: Pick<Storage, 'getItem' | 'setItem' | 'removeItem'>,
): void {
  try {
    if (version) {
      storage.setItem(DISMISSAL_KEY, version)
    } else {
      storage.removeItem(DISMISSAL_KEY)
    }
  } catch {
    // storage unavailable (private mode) — dismissal is then session-only
  }
}

/** Condenses release notes (markdown or electron-updater HTML) into short "What's new" lines. */
export function summarizeReleaseNotes(notes: string | undefined, maxLines = 3): string[] {
  if (!notes) return []
  const out: string[] = []
  for (const raw of notes.split('\n')) {
    let line = raw
      .trim()
      .replace(/<br\s*\/?>/gi, ' ')
      .replace(/<[^>]+>/g, '') // electron-updater may deliver markdown rendered to HTML
      .replace(/&amp;/g, '&')
      .replace(/&quot;/g, '"')
      .replace(/&#39;/g, "'")
      .replace(/&lt;/g, '<')
      .replace(/&gt;/g, '>')
    if (/^#{1,6}\s/.test(line)) continue // markdown headings never make good summary lines
    line = line
      .replace(/^[-*#\s]+/, '')
      .replace(/\*\*/g, '') // bold markers that survived HTML rendering
      .replace(/`([^`]+)`/g, '$1')
      .trim()
    if (!line) continue
    if (/^(what'?s changed|changelog)/i.test(line)) continue
    if (/^\[?\d+\.\d+\.\d+\]?\s*[-—]/.test(line)) continue // version-date headings
    out.push(line)
    if (out.length >= maxLines) break
  }
  return out
}

/** Formats an ISO release date for display; returns null when unparseable. */
export function formatReleaseDate(iso: string | undefined): string | null {
  if (!iso) return null
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return null
  return date.toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' })
}
