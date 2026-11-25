interface AndroidBridge {
  getTokens(): string
  onSessionReady(): void
}

declare global {
  interface Window {
    AndroidBridge?: AndroidBridge
    __ZENKAI_TOKENS__?: {
      access_token: string
      refresh_token: string
      expires_at?: number
    }
  }
}

export function getTokensFromAndroid(): {
  access_token: string
  refresh_token: string
  expires_at?: number
} | null {
  if (window.__ZENKAI_TOKENS__) {
    return window.__ZENKAI_TOKENS__
  }

  if (window.AndroidBridge?.getTokens) {
    try {
      const json = window.AndroidBridge.getTokens()
      const tokens = JSON.parse(json)
      window.__ZENKAI_TOKENS__ = tokens
      return tokens
    } catch (e) {
      console.error('[AndroidBridge] Failed to parse tokens:', e)
    }
  }

  const hash = window.location.hash
  const params = new URLSearchParams(hash.replace('#', ''))
  const access_token = params.get('access_token')
  const refresh_token = params.get('refresh_token')
  const expires_at = params.get('expires_at')

  if (access_token && refresh_token) {
    const tokens = {
      access_token,
      refresh_token,
      expires_at: expires_at ? parseInt(expires_at, 10) : undefined,
    }
    window.__ZENKAI_TOKENS__ = tokens
    return tokens
  }

  return null
}

export function notifyAndroidReady(): void {
  if (window.AndroidBridge?.onSessionReady) {
    window.AndroidBridge.onSessionReady()
  }
}