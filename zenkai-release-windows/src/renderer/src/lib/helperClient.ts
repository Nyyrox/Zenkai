import { useSyncExternalStore } from 'react'

export const HELPER_DEFAULT_PORT = 48912

export interface HelperHealthState {
  connected: boolean
  checking: boolean
  version?: string
  port: number
  capabilities: string[]
  tokenCached?: boolean
  requests?: number
  activeStreams?: number
  lastActivity?: string
  baseUrl?: string
}

function defaultBridgeOrigin(): string {
  if (typeof window !== 'undefined') {
    const injected = window.zenkai?.serverUrl || window.__ZENKAI_COMPANION__?.serverUrl
    if (injected) return injected.replace(/\/+$/, '')
    if (window.location.port === String(HELPER_DEFAULT_PORT)) {
      return window.location.origin
    }
  }
  return `http://127.0.0.1:${HELPER_DEFAULT_PORT}`
}

let state: HelperHealthState = {
  connected: false,
  checking: false,
  port: HELPER_DEFAULT_PORT,
  capabilities: [],
}

const listeners = new Set<() => void>()
const emit = () => listeners.forEach((fn) => fn())
const subscribe = (fn: () => void) => {
  listeners.add(fn)
  return () => {
    listeners.delete(fn)
  }
}

let lastProbeAt = 0
let missCount = 0
let activeBaseUrl = ''
let activeProbe: Promise<boolean> | null = null
let loopStarted = false

export function isHelperApkActive(): boolean {
  return state.connected
}

export function getHelperBaseUrl(): string {
  return activeBaseUrl || defaultBridgeOrigin()
}

export function isLocalHelperUrl(url: string | undefined | null): boolean {
  if (!url) return false
  if (url.startsWith('http://127.0.0.1:') || url.startsWith('http://localhost:')) return true
  const base = getHelperBaseUrl()
  return Boolean(base && url.startsWith(base))
}

export function getHelperState(): HelperHealthState {
  return state
}

export function helperHas(cap: string): boolean {
  return state.connected && state.capabilities.includes(cap)
}

async function tryProbeOrigin(base: string, timeoutMs = 1800): Promise<any | null> {
  const ctl = new AbortController()
  const timer = window.setTimeout(() => ctl.abort(), timeoutMs)
  try {
    const res = await fetch(`${base}/health`, {
      method: 'GET',
      signal: ctl.signal,
      cache: 'no-store',
    })
    if (!res.ok) return null
    const data = await res.json().catch(() => null)
    if (data?.ok && (data.service === 'zenkai-helper' || data.service === 'zenkai-desktop-bridge')) {
      return data
    }
    return null
  } catch {
    return null
  } finally {
    window.clearTimeout(timer)
  }
}

export async function probeHelperBridge(force = false): Promise<boolean> {
  if (typeof window === 'undefined') return false
  const now = Date.now()
  if (!force && now - lastProbeAt < (state.connected ? 5500 : 1000)) {
    return state.connected
  }
  if (activeProbe) return activeProbe

  activeProbe = (async () => {
    lastProbeAt = Date.now()
    if (!state.connected) {
      state = { ...state, checking: true }
      emit()
    }
    try {
      const origin = defaultBridgeOrigin()
      const candidates = Array.from(
        new Set(
          [
            activeBaseUrl,
            origin,
            `http://127.0.0.1:${HELPER_DEFAULT_PORT}`,
            `http://localhost:${HELPER_DEFAULT_PORT}`,
          ].filter(Boolean),
        ),
      )

      let hitBase: string | null = null
      let hitData: any = null
      for (const candidate of candidates) {
        const d = await tryProbeOrigin(candidate)
        if (d) {
          hitBase = candidate
          hitData = d
          break
        }
      }

      if (hitBase && hitData) {
        missCount = 0
        activeBaseUrl = hitBase
        state = {
          connected: true,
          checking: false,
          version: hitData.version || '1.3.0',
          port: hitData.port || HELPER_DEFAULT_PORT,
          capabilities: Array.isArray(hitData.capabilities) ? hitData.capabilities : [],
          tokenCached: hitData.stats?.tokenCached,
          requests: hitData.stats?.requests,
          activeStreams: hitData.stats?.activeStreams,
          lastActivity: hitData.stats?.lastActivity,
          baseUrl: hitBase,
        }
        emit()
        return true
      }

      missCount++
      if (!state.connected || missCount >= 3 || force) {
        state = { ...state, connected: false, checking: false }
        emit()
      } else {
        state = { ...state, checking: false }
        emit()
      }
      return state.connected
    } finally {
      activeProbe = null
    }
  })()

  return activeProbe
}

export const probeHelperApk = probeHelperBridge

function ensureLoop() {
  if (loopStarted || typeof window === 'undefined') return
  loopStarted = true
  void probeHelperBridge(true)
  window.setInterval(() => {
    void probeHelperBridge(false)
  }, 5000)
}

export function useHelperBridge(): HelperHealthState {
  ensureLoop()
  return useSyncExternalStore(subscribe, getHelperState, getHelperState)
}

export const useHelperApk = useHelperBridge

export async function refreshHelperToken(): Promise<boolean> {
  if (typeof window === 'undefined') return false
  if (window.zenkai?.server?.refreshToken) {
    try {
      const res = await window.zenkai.server.refreshToken()
      await probeHelperBridge(true)
      return Boolean(res?.success)
    } catch {}
  }
  const ok = state.connected || (await probeHelperBridge(true))
  if (!ok) return false
  try {
    const res = await fetch(`${getHelperBaseUrl()}/api/moviebox/token?force=1`, { cache: 'no-store' })
    const data = await res.json().catch(() => null)
    await probeHelperBridge(true)
    return Boolean(data?.success)
  } catch {
    return false
  }
}
