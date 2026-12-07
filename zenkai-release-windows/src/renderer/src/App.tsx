import { lazy, Suspense, useEffect, useState, useCallback } from 'react'
import { Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import { ErrorBoundary } from './components/ErrorBoundary'
import { AniListDownBanner } from './components/AniListDownBanner'
import { Footer } from './components/Footer'
import { MobileDock } from './components/MobileDock'
import { DesktopSidebar } from './components/DesktopSidebar'
import { DesktopHeader } from './components/DesktopHeader'
import { MobileHeader } from './components/MobileHeader'
import { NavDrawer } from './components/NavDrawer'
import { ScrollProgress } from './components/ScrollProgress'
import { ScrollToTop } from './components/ScrollToTop'
import { TopLoader } from './components/TopLoader'
import { PageLoader } from './components/PageLoader'
import { ShieldGate } from './components/ShieldGate'
import { ApiIntro } from './components/ApiIntro'
import { WelcomeNotes } from './components/WelcomeNotes'
import { PreReleaseNotice } from './components/PreReleaseNotice'
import { ShortcutsHelp } from './components/ShortcutsHelp'
import { Toaster } from './components/Toaster'
import { UpdatePrompt } from './components/UpdatePrompt'
import { UnifiedSearchModal } from './components/UnifiedSearchModal'
import { ChangelogModal } from './components/ChangelogModal'
import { ChooseUsernameModal } from './components/ChooseUsernameModal'
import { SystemLevelUpModal } from './components/ascension/SystemLevelUpModal'
import { evaluateDailyLoginStreak } from './lib/ascension/ascensionStore'
import { useTrackHistory } from './lib/backToDetails'
import { initAniListSync } from './lib/anilist'
import { useApplyTvMode } from './lib/keys'
import { useSpatialNav } from './lib/spatial'
import { useDesktopNavigation } from './hooks/useDesktopNavigation'
import { isDetailsPath, isReaderPath, isWatchPath, sectionOf } from './lib/sections'
import { useAuth } from './context/AuthContext'
import { checkDailySync } from './lib/sync'
import { toast } from './lib/toast'
import { cn } from './lib/utils'

// Split out lazy pages
const LandingPage = lazy(() => import('./pages/LandingPage'))
const UnifiedHomePage = lazy(() => import('./pages/UnifiedHomePage'))
const DiscoverPage = lazy(() => import('./pages/DiscoverPage'))
const ExtensionDetailsPage = lazy(() => import('./pages/ExtensionDetailsPage'))
const ExtensionWatchPage = lazy(() => import('./pages/ExtensionWatchPage'))
const DetailsPage = lazy(() => import('./pages/DetailsPage'))
const SchedulePage = lazy(() => import('./pages/SchedulePage'))
const WatchPage = lazy(() => import('./pages/WatchPage'))
const ListPage = lazy(() => import('./pages/ListPage'))
const AppPage = lazy(() => import('./pages/AppPage'))
const ExtensionPage = lazy(() => import('./pages/ExtensionPage'))
const NovelDetailsPage = lazy(() => import('./pages/NovelDetailsPage'))
const NovelReaderPage = lazy(() => import('./pages/NovelReaderPage'))
const MangaDetailsPage = lazy(() => import('./pages/MangaDetailsPage'))
const MangaReaderPage = lazy(() => import('./pages/MangaReaderPage'))
const MovieDetailsPage = lazy(() => import('./pages/MovieDetailsPage'))
const MovieWatchPage = lazy(() => import('./pages/MovieWatchPage'))
const ProfilePage = lazy(() => import('./pages/ProfilePage'))
const PublicProfilePage = lazy(() => import('./pages/PublicProfilePage'))
const MessagesPage = lazy(() => import('./pages/MessagesPage'))
const RankingPage = lazy(() => import('./pages/RankingPage'))
const CommunityPage = lazy(() => import('./pages/CommunityPage'))
const WatchPartyPage = lazy(() => import('./pages/WatchPartyPage'))
const AniListCallbackPage = lazy(() => import('./pages/AniListCallbackPage'))
const AuthCallbackPage = lazy(() => import('./pages/AuthCallbackPage'))
const FindPage = lazy(() => import('./pages/FindPage'))
const BustedPage = lazy(() => import('./pages/BustedPage'))
const EmbedPage = lazy(() => import('./pages/EmbedPage'))
const DocsPage = lazy(() => import('./pages/DocsPage'))
const CallPage = lazy(() => import('./pages/CallPage'))
const ExtensionGuidePage = lazy(() => import('./pages/ExtensionGuidePage'))
const SupportPage = lazy(() => import('./pages/SupportPage'))
const AscensionPage = lazy(() => import('./pages/AscensionPage'))
const DownloadsPage = lazy(() => import('./pages/DownloadsPage'))
const NotFoundPage = lazy(() => import('./pages/NotFoundPage'))

export default function App() {
  const { pathname } = useLocation()
  const navigate = useNavigate()

  // Sidebar collapse state
  const [sidebarCollapsed, setSidebarCollapsed] = useState<boolean>(() => {
    try {
      return localStorage.getItem('zk_sidebar_collapsed') === 'true'
    } catch {
      return false
    }
  })

  const toggleSidebar = useCallback(() => {
    setSidebarCollapsed((prev) => {
      const next = !prev
      try {
        localStorage.setItem('zk_sidebar_collapsed', String(next))
      } catch {}
      return next
    })
  }, [])

  // Mobile navigation drawer state
  const [drawerOpen, setDrawerOpen] = useState(false)

  // Redirect OAuth callbacks landing at root back to /profile
  useEffect(() => {
    if (pathname === '/' && (window.location.hash.includes('access_token=') || window.location.search.includes('code='))) {
      navigate('/profile' + window.location.search + window.location.hash, { replace: true })
    }
  }, [pathname, navigate])

  const reader = isReaderPath(pathname) // Novel / manga readers are full-screen
  const isEmbed = pathname === '/embed' || pathname.startsWith('/embed/')
  const isApi = pathname === '/api' || pathname.startsWith('/api') || pathname === '/docs'
  const isMessages = pathname.startsWith('/messages')
  const isCommunity = pathname.startsWith('/community') // full-screen chat: no footer, no bottom dock
  const inChat = /^\/messages\/[^/]+$/.test(pathname)
  const isCall = pathname === '/call'
  const isAuth = pathname.startsWith('/auth/') || pathname === '/login'
  const gate = pathname === '/landing'
  const bare = gate || pathname === '/busted' || isEmbed || reader || isWatchPath(pathname) || isCall || isMessages || isAuth
  const section = sectionOf(pathname)

  const isDesktop = typeof window !== 'undefined' && Boolean(window.zenkai?.isDesktop)
  const showNav = !bare && (!isDetailsPath(pathname) || isDesktop) && !isApi
  const showDesktopHeader = !gate && pathname !== '/busted' && !isEmbed && !reader && !isApi

  useDesktopNavigation()
  useTrackHistory()
  useApplyTvMode()
  useSpatialNav()
  useEffect(() => initAniListSync(), [])
  useEffect(() => {
    evaluateDailyLoginStreak()
  }, [])
  const { user } = useAuth()
  useEffect(() => {
    if (user?.id) void checkDailySync(user.id)
  }, [user?.id])

  // Handle OS download completion notification click
  useEffect(() => {
    if (typeof window === 'undefined' || !window.zenkai?.onNotifyClick) return
    const unbind = window.zenkai.onNotifyClick(({ id: downloadId }) => {
      navigate('/downloads')
      toast(`Download completed: ${downloadId}`, 'info')
    })
    return () => {
      unbind?.()
    }
  }, [navigate])

  useEffect(() => {
    document.documentElement.dataset.section = section ?? 'hub'
  }, [section])

  return (
    <div className="flex min-h-screen w-full max-w-full flex-col overflow-x-clip bg-background text-foreground">
      <TopLoader />
      {!bare && !isApi && <ScrollProgress />}
      <ScrollToTop />
      {!bare && !isApi && <AniListDownBanner />}

      {/* Desktop Left Collapsible Sidebar */}
      {showNav && (
        <DesktopSidebar collapsed={sidebarCollapsed} onToggle={toggleSidebar} />
      )}

      {/* Mobile Top Header */}
      {showNav && (
        <MobileHeader onOpenDrawer={() => setDrawerOpen(true)} />
      )}

      {/* Mobile Navigation Drawer (off-canvas sidebar for mobile devices) */}
      <NavDrawer open={drawerOpen} onClose={() => setDrawerOpen(false)} />

      {/* Main Content Area with Left Padding for Desktop Sidebar & Top Padding for Mobile Header */}
      <div
        className={cn(
          'transition-[padding-left] duration-200 ease-out flex-1 flex flex-col w-full min-w-0 max-w-full overflow-x-clip [&>*]:w-full [&>*]:min-w-0',
          showNav
            ? cn(
                sidebarCollapsed ? 'md:pl-[68px]' : 'md:pl-56',
                // pages that open with a full-bleed hero slide under the clear mobile header
                pathname === '/' || pathname === '/home' || pathname === '/movies' ? 'pt-0' : 'pt-14 md:pt-0'
              )
            : 'pl-0 pt-0'
        )}
      >
        {showDesktopHeader && <DesktopHeader />}
        <ErrorBoundary resetKey={pathname}>
          <Suspense fallback={<PageLoader />}>
            <Routes>
              <Route path="/" element={<UnifiedHomePage />} />
              <Route path="/landing" element={<LandingPage />} />
              <Route path="/home" element={<UnifiedHomePage />} />
              <Route path="/trending" element={<DiscoverPage defaultTab="anime" defaultSort="TRENDING_DESC" />} />
              <Route path="/popular" element={<DiscoverPage defaultTab="anime" />} />
              <Route path="/top" element={<DiscoverPage defaultTab="anime" defaultSort="SCORE_DESC" />} />
              <Route path="/browse" element={<DiscoverPage defaultTab="anime" />} />
              <Route path="/list" element={<ListPage />} />
              <Route path="/watchlist" element={<ListPage />} />
              <Route path="/schedule" element={<SchedulePage />} />
              <Route path="/app" element={<AppPage />} />
              <Route path="/extension" element={<ExtensionPage />} />
              <Route path="/extension/item" element={<ExtensionDetailsPage />} />
              <Route path="/extension/watch" element={<ExtensionWatchPage />} />
              <Route path="/extension/how-to" element={<ExtensionGuidePage />} />
              <Route path="/companion" element={<ExtensionPage />} />
              <Route path="/profile" element={<ProfilePage />} />
              <Route path="/settings" element={<ProfilePage />} />
              <Route path="/u/:username" element={<PublicProfilePage />} />
              <Route path="/user/:username" element={<PublicProfilePage />} />
              <Route path="/messages" element={<MessagesPage />} />
              <Route path="/messages/:partnerHandle" element={<MessagesPage />} />
              <Route path="/call" element={<CallPage />} />
              <Route path="/community" element={<CommunityPage />} />
              <Route path="/ranking" element={<RankingPage />} />
              <Route path="/watchparty" element={<WatchPartyPage />} />
              <Route path="/watchtogether" element={<WatchPartyPage />} />
              <Route path="/auth/anilist" element={<AniListCallbackPage />} />
              <Route path="/auth/callback" element={<AuthCallbackPage />} />
              <Route path="/auth/login" element={<AuthCallbackPage />} />
              <Route path="/login" element={<AuthCallbackPage />} />
              {/* Novels */}
              <Route path="/novel" element={<UnifiedHomePage initialCategory="novel" />} />
              <Route path="/novel/find" element={<DiscoverPage defaultTab="novel" />} />
              <Route path="/manga/find" element={<DiscoverPage defaultTab="manga" />} />
              <Route path="/novel/:source/:slug" element={<NovelDetailsPage />} />
              <Route path="/novel/:source/:slug/read/:chapter" element={<NovelReaderPage />} />
              {/* Manga */}
              <Route path="/manga" element={<UnifiedHomePage initialCategory="manga" />} />
              <Route path="/manga/browse" element={<DiscoverPage defaultTab="manga" />} />
              <Route path="/manga/:id" element={<MangaDetailsPage />} />
              <Route path="/manga/:id/read/:chapterId" element={<MangaReaderPage />} />
              {/* Movies & TV */}
              <Route path="/movies" element={<UnifiedHomePage initialCategory="movies" />} />
              <Route path="/movies/browse" element={<DiscoverPage defaultTab="movies" />} />
              <Route path="/movies/watch/:type/:id" element={<MovieWatchPage />} />
              <Route path="/movies/:type/:id" element={<MovieDetailsPage />} />
              <Route path="/watch/:id" element={<WatchPage />} />
              <Route path="/anime/:id" element={<DetailsPage />} />
              <Route path="/details/:id" element={<DetailsPage />} />
              <Route path="/mal/:id" element={<DetailsPage />} />
              <Route path="/embed" element={<EmbedPage />} />
              <Route path="/embed/:id" element={<EmbedPage />} />
              <Route path="/embed/:id/:ep" element={<EmbedPage />} />
              <Route path="/api" element={<DocsPage />} />
              <Route path="/api/docs" element={<DocsPage />} />
              <Route path="/docs" element={<DocsPage />} />
              <Route path="/downloads" element={<DownloadsPage />} />
              <Route path="/support" element={<SupportPage />} />
              <Route path="/ascension" element={<AscensionPage />} />
              <Route path="/ascend" element={<AscensionPage />} />
              <Route path="/missions" element={<AscensionPage />} />
              <Route path="/quests" element={<AscensionPage />} />
              <Route path="/busted" element={<BustedPage />} />
              <Route path="*" element={<NotFoundPage />} />
            </Routes>
          </Suspense>
        </ErrorBoundary>

        {!bare && !isApi && !isMessages && !isCommunity && <Footer />}
      </div>

      {!bare && !isApi && !inChat && !isCommunity && <MobileDock onOpenDrawer={() => setDrawerOpen(true)} />}
      {!bare && !isApi && <UnifiedSearchModal />}
      <Toaster />
      <UpdatePrompt />
      <SystemLevelUpModal />
      <ShortcutsHelp />
      <ShieldGate />
      <ChangelogModal />
      <ChooseUsernameModal />
      <PreReleaseNotice enabled={!bare} />
      <WelcomeNotes enabled={!isApi && !isEmbed && !reader && !isWatchPath(pathname) && !isCall && !isMessages && pathname !== '/busted'} />
      {!isApi && !isEmbed && !reader && !isWatchPath(pathname) && pathname !== '/busted' && <ApiIntro />}
    </div>
  )
}
