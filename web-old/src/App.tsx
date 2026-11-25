import { Suspense, lazy, useEffect, useState } from 'react'
import { Routes, Route, Navigate } from 'react-router-dom'
import { initializeSessionFromAndroid, onAuthStateChange } from './lib/supabase'
import { getTokensFromAndroid, notifyAndroidReady } from './lib/androidBridge'
import { Loader } from './components/Loader'

const ProfilePage = lazy(() => import('./pages/ProfilePage').then(m => ({ default: m.ProfilePage })))
const AscensionPage = lazy(() => import('./pages/AscensionPage').then(m => ({ default: m.AscensionPage })))
const WatchTogetherPage = lazy(() => import('./pages/WatchTogetherPage').then(m => ({ default: m.WatchTogetherPage })))
const CinePlayerPage = lazy(() => import('./pages/CinePlayerPage').then(m => ({ default: m.CinePlayerPage })))
const ProfileCustomizePage = lazy(() => import('./pages/ProfileCustomizePage').then(m => ({ default: m.ProfileCustomizePage })))

function App() {
  const [sessionReady, setSessionReady] = useState(false)
  const [initError, setInitError] = useState<string | null>(null)

  useEffect(() => {
    let mounted = true

    async function init() {
      const tokens = getTokensFromAndroid()

      if (tokens) {
        const result = await initializeSessionFromAndroid(tokens)
        if (mounted) {
          if (result.success) {
            setSessionReady(true)
            notifyAndroidReady()
          } else {
            setInitError(result.error || 'Failed to restore session')
            setSessionReady(true)
          }
        }
      } else {
        if (mounted) {
          setInitError('No session tokens from Android')
          setSessionReady(true)
        }
      }
    }

    init()

    const { data: { subscription } } = onAuthStateChange((session) => {
      if (session) {
        console.log('[Auth] Session active:', session.user.id)
      } else {
        console.log('[Auth] No session')
      }
    })

    return () => {
      mounted = false
      subscription.unsubscribe()
    }
  }, [])

  if (!sessionReady) {
    return <Loader fullScreen />
  }

  if (initError) {
    return (
      <div style={{
        display: 'flex', alignItems: 'center', justifyContent: 'center',
        height: '100vh', padding: '20px', textAlign: 'center'
      }}>
        <div className="card-elevated" style={{ padding: '40px', maxWidth: '400px' }}>
          <div className="loader" style={{ margin: '0 auto 20px' }} />
          <h2 style={{ marginBottom: '12px' }}>Session Required</h2>
          <p style={{ color: 'var(--text-secondary)', marginBottom: '24px' }}>
            {initError}. Please log in from the native app.
          </p>
          <button className="btn-primary" onClick={() => window.location.href = 'zenkai://profile'}>
            Open Native App
          </button>
        </div>
      </div>
    )
  }

  return (
    <Suspense fallback={<Loader fullScreen />}>
      <Routes>
        <Route path="/profile" element={<ProfilePage />} />
        <Route path="/profile/ascension" element={<AscensionPage />} />
        <Route path="/profile/customize" element={<ProfileCustomizePage />} />
        <Route path="/watch-together/:roomId" element={<WatchTogetherPage />} />
        <Route path="/player/:animeId/:episode" element={<CinePlayerPage />} />
        <Route path="*" element={<Navigate to="/profile" replace />} />
      </Routes>
    </Suspense>
  )
}

export default App