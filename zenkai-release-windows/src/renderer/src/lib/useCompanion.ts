import { useEffect, useState } from 'react'

export const LATEST_EXTENSION_VERSION = '1.3.0'

export interface CompanionInfo {
  installed: boolean
  version?: string
  isOutdated: boolean
  capabilities?: string[]
  desktop?: boolean
}

export function isVersionOlder(current?: string, latest: string = LATEST_EXTENSION_VERSION): boolean {
  if (!current) return false
  const cParts = current.split('.').map((n) => parseInt(n, 10) || 0)
  const lParts = latest.split('.').map((n) => parseInt(n, 10) || 0)
  for (let i = 0; i < Math.max(cParts.length, lParts.length); i++) {
    const c = cParts[i] || 0
    const l = lParts[i] || 0
    if (c < l) return true
    if (c > l) return false
  }
  return false
}

function readDatasetCaps(): string[] | undefined {
  if (typeof document === 'undefined') return undefined
  const attr = document.documentElement?.dataset?.zenkaiCompanionCaps
  return attr ? attr.split(',').filter(Boolean) : undefined
}

/** Capability announced by the companion engine: via window.__ZENKAI_COMPANION__, dataset, or Electron preload. */
export function companionHas(cap: string): boolean {
  if (typeof window === 'undefined') return false
  const fromWindow = window.__ZENKAI_COMPANION__?.capabilities
  if (Array.isArray(fromWindow) && fromWindow.includes(cap)) return true
  const dsCaps = readDatasetCaps()
  return Boolean(dsCaps && dsCaps.includes(cap))
}

export function isCompanionActive(): boolean {
  if (typeof window === 'undefined') return false
  if (window.__ZENKAI_COMPANION__?.active) return true
  if (window.zenkai?.isDesktop) return true
  if (typeof document !== 'undefined' && document.documentElement?.dataset?.zenkaiCompanion === 'true') {
    return true
  }
  return false
}

export function useCompanion(): CompanionInfo {
  const [info, setInfo] = useState<CompanionInfo>(() => {
    const active = isCompanionActive()
    const meta = typeof window !== 'undefined' ? window.__ZENKAI_COMPANION__ : undefined
    const isDesk = Boolean(meta?.desktop || (typeof window !== 'undefined' && window.zenkai?.isDesktop))
    const ver =
      meta?.version ||
      (typeof document !== 'undefined' ? document.documentElement?.dataset?.zenkaiCompanionVersion : undefined) ||
      (isDesk ? LATEST_EXTENSION_VERSION : undefined)
    return {
      installed: active,
      version: ver,
      isOutdated: active ? isVersionOlder(ver) : false,
      capabilities: meta?.capabilities || readDatasetCaps(),
      desktop: isDesk,
    }
  })

  useEffect(() => {
    const onReady = (e: Event) => {
      const detail = (e as CustomEvent)?.detail
      const meta = window.__ZENKAI_COMPANION__
      const isDesk = Boolean(detail?.desktop || meta?.desktop || window.zenkai?.isDesktop)
      const ver =
        detail?.version ||
        meta?.version ||
        document.documentElement?.dataset?.zenkaiCompanionVersion ||
        (isDesk ? LATEST_EXTENSION_VERSION : '1.0.0')
      setInfo({
        installed: true,
        version: ver,
        isOutdated: isVersionOlder(ver),
        capabilities: detail?.capabilities || meta?.capabilities || readDatasetCaps(),
        desktop: isDesk,
      })
    }

    window.addEventListener('zenkai:companion-ready', onReady)
    window.addEventListener('zenkai:companion-pong', onReady)

    window.dispatchEvent(new CustomEvent('zenkai:ping-companion'))

    const t = window.setInterval(() => {
      if (isCompanionActive() && !info.installed) {
        const meta = window.__ZENKAI_COMPANION__
        const isDesk = Boolean(meta?.desktop || window.zenkai?.isDesktop)
        const ver =
          meta?.version ||
          document.documentElement?.dataset?.zenkaiCompanionVersion ||
          (isDesk ? LATEST_EXTENSION_VERSION : '1.0.0')
        setInfo({
          installed: true,
          version: ver,
          isOutdated: isVersionOlder(ver),
          capabilities: meta?.capabilities || readDatasetCaps(),
          desktop: isDesk,
        })
      }
    }, 1000)

    return () => {
      window.removeEventListener('zenkai:companion-ready', onReady)
      window.removeEventListener('zenkai:companion-pong', onReady)
      window.clearInterval(t)
    }
  }, [info.installed])

  return info
}
