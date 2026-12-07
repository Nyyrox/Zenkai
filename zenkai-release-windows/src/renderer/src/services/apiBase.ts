import { isDesktopApp } from '../lib/shield'

/** Client for the Zenkai API (local Desktop Engine when in Electron, or VITE_API_BASE when configured). */
export const DEFAULT_API_BASE = (import.meta.env.VITE_API_BASE as string | undefined) || 'http://127.0.0.1:48912'

export function getApiBase(): string {
  const envBase = import.meta.env.VITE_API_BASE as string | undefined
  if (envBase) return envBase.replace(/\/+$/, '')

  if (typeof window !== 'undefined') {
    const desktopUrl = window.zenkai?.serverUrl || window.__ZENKAI_COMPANION__?.serverUrl
    if (desktopUrl) return desktopUrl.replace(/\/+$/, '')
    if (window.location.protocol === 'file:' || isDesktopApp()) {
      return 'http://127.0.0.1:48912'
    }
  }
  return DEFAULT_API_BASE
}

export const BASE = getApiBase()

/** Root-relative API paths (e.g. /api/stream or /proxy?url=...) resolve to the active API base. */
export const apiUrl = (path: string): string => (path.startsWith('/') ? getApiBase() + path : path)
