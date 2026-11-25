import { useState, useEffect } from 'react'
import { supabase } from '../lib/supabase'
import { CloudProfile, AscensionData, HunterRank } from '../types'
import { Loader, Skeleton } from './Loader'

const RANKS: HunterRank[] = [
  { name: 'G', title: 'G-Rank Hunter', color: '#6b7280', minLevel: 1, maxLevel: 9, icon: '🏅' },
  { name: 'F', title: 'F-Rank Hunter', color: '#9ca3af', minLevel: 10, maxLevel: 19, icon: '🏅' },
  { name: 'E', title: 'E-Rank Hunter', color: '#d1d5db', minLevel: 20, maxLevel: 29, icon: '🥉' },
  { name: 'D', title: 'D-Rank Hunter', color: '#f59e0b', minLevel: 30, maxLevel: 39, icon: '🥈' },
  { name: 'C', title: 'C-Rank Hunter', color: '#eab308', minLevel: 40, maxLevel: 49, icon: '🥇' },
  { name: 'B', title: 'B-Rank Hunter', color: '#38bdf8', minLevel: 50, maxLevel: 59, icon: '💎' },
  { name: 'A', title: 'A-Rank Hunter', color: '#a78bfa', minLevel: 60, maxLevel: 69, icon: '💎' },
  { name: 'S', title: 'S-Rank Hunter', color: '#e11d48', minLevel: 70, maxLevel: 79, icon: '👑' },
  { name: 'SS', title: 'SS-Rank Hunter', color: '#fb923c', minLevel: 80, maxLevel: 89, icon: '👑' },
  { name: 'SSS', title: 'SSS-Rank Hunter', color: '#f472b6', minLevel: 90, maxLevel: 99, icon: '🔥' },
  { name: 'NATIONAL', title: 'National Level Hunter', color: '#ffffff', minLevel: 100, maxLevel: 999, icon: '👑' },
]

export function calculateLevelProgress(totalXp: number): AscensionData {
  let level = 1
  let xpForNext = 100
  let cumulativeXp = 0

  while (totalXp >= cumulativeXp + xpForNext) {
    cumulativeXp += xpForNext
    level++
    xpForNext = Math.floor(100 * Math.pow(1.15, level - 1))
  }

  const xpIntoCurrentLevel = totalXp - cumulativeXp
  const xpNeededForThisLevel = xpForNext
  const percent = (xpIntoCurrentLevel / xpNeededForThisLevel) * 100

  const rank = RANKS.find(r => level >= r.minLevel && level <= r.maxLevel) || RANKS[0]

  return { level, xp: totalXp, xpIntoCurrentLevel, xpNeededForThisLevel, percent, rank }
}

export function getHunterRank(level: number): HunterRank {
  return RANKS.find(r => level >= r.minLevel && level <= r.maxLevel) || RANKS[0]
}

interface ProfileHeaderProps {
  profile: CloudProfile
  onEditProfile: () => void
  onEditBanner: () => void
  onNavigate: (path: string) => void
}

export function ProfileHeader({ profile, onEditProfile, onEditBanner, onNavigate }: ProfileHeaderProps) {
  const [ascension, setAscension] = useState<AscensionData | null>(null)
  const [bannerLoaded, setBannerLoaded] = useState(false)
  const [avatarLoaded, setAvatarLoaded] = useState(false)

  useEffect(() => {
    const totalXp = profile.total_xp || profile.exp || 0
    setAscension(calculateLevelProgress(totalXp))
  }, [profile.total_xp, profile.exp])

  const displayName = profile.display_name || 'Zenkai User'
  const username = profile.username ? `@${profile.username.replace('@', '')}` : ''
  const avatarUrl = profile.avatar_url || 'https://s4.anilist.co/file/anilistcdn/character/large/b127691-9zqh1xpIubn7.png'
  const bannerUrl = profile.banner_url
  const frameUrl = profile.frame || profile.avatar_decoration
  const level = ascension?.level || profile.level || 1
  const rank = ascension?.rank || getHunterRank(level)
  const streak = profile.streak_count || 0

  const resolvedFrameUrl = frameUrl?.startsWith('http') ? frameUrl : frameUrl ? `https://cdn.jsdelivr.net/gh/SillyTavern/SillyTavern-AvatarDecorations@main/png/${frameUrl}.png` : null

  return (
    <div className="fade-in">
      <div
        style={{
          position: 'relative',
          height: 210,
          background: '#141416',
          overflow: 'hidden',
        }}
      >
        {bannerUrl ? (
          <img
            src={bannerUrl}
            alt="Profile Banner"
            style={{
              width: '100%',
              height: '100%',
              objectFit: 'cover',
              opacity: bannerLoaded ? 1 : 0,
              transition: 'opacity 0.3s ease',
            }}
            onLoad={() => setBannerLoaded(true)}
          />
        ) : (
          <div
            style={{
              width: '100%',
              height: '100%',
              background: 'linear-gradient(180deg, rgba(225,29,72,0.2) 0%, #141416 50%, var(--bg) 100%)',
            }}
          />
        )}

        <div
          style={{
            position: 'absolute',
            inset: 0,
            background: 'linear-gradient(180deg, rgba(0,0,0,0.8) 0%, transparent 40%, transparent 60%, var(--bg) 100%)',
          }}
        />

        <div
          style={{
            position: 'absolute',
            top: 0,
            left: 0,
            right: 0,
            height: 90,
            background: 'linear-gradient(180deg, rgba(0,0,0,0.8) 0%, transparent 100%)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            padding: '16px',
            zIndex: 10,
          }}
        >
          <button
            onClick={() => onNavigate('back')}
            style={{
              width: 38,
              height: 38,
              borderRadius: '50%',
              background: 'rgba(0,0,0,0.5)',
              border: '1px solid var(--border)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: 'var(--text)',
              cursor: 'pointer',
            }}
          >
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
              <path d="M19 12H5M12 19l-7-7 7-7" />
            </svg>
          </button>
          <div style={{ width: 38 }} />
        </div>

        <div
          style={{
            position: 'absolute',
            bottom: 0,
            left: 20,
            right: 20,
            display: 'flex',
            alignItems: 'flex-end',
            paddingBottom: 20,
            zIndex: 10,
          }}
        >
          <div
            style={{
              position: 'relative',
              width: 96,
              height: 96,
              transform: 'translateY(36px)',
            }}
          >
            <div
              style={{
                position: 'absolute',
                inset: -12,
                borderRadius: '50%',
                zIndex: 0,
              }}
            >
              {resolvedFrameUrl && (
                <img
                  src={resolvedFrameUrl}
                  alt="Avatar Frame"
                  style={{
                    width: '100%',
                    height: '100%',
                    objectFit: 'contain',
                    borderRadius: '50%',
                    imageRendering: 'pixelated',
                  }}
                />
              )}
            </div>

            <img
              src={avatarUrl}
              alt={displayName}
              style={{
                width: 92,
                height: 92,
                borderRadius: '50%',
                border: '3px solid var(--bg)',
                objectFit: 'cover',
                position: 'relative',
                zIndex: 1,
                opacity: avatarLoaded ? 1 : 0,
                transition: 'opacity 0.3s ease',
              }}
              onLoad={() => setAvatarLoaded(true)}
            />

            <div
              style={{
                position: 'absolute',
                bottom: -4,
                left: '50%',
                transform: 'translateX(-50%)',
                background: '#0b0c0f',
                border: '1px solid #2e3340',
                borderRadius: '999px',
                padding: '2px 8px',
                display: 'flex',
                alignItems: 'center',
                gap: 4,
                zIndex: 2,
              }}
            >
              <span style={{ fontSize: '7.5px', fontFamily: 'JetBrains Mono, monospace', fontWeight: 700, color: '#9298a4', letterSpacing: '0.5px' }}>LV</span>
              <span style={{ fontSize: '11px', fontFamily: 'JetBrains Mono, monospace', fontWeight: 700, color: 'white' }}>{level}</span>
            </div>

            <button
              onClick={onEditProfile}
              style={{
                position: 'absolute',
                top: -4,
                right: -4,
                width: 24,
                height: 24,
                borderRadius: '50%',
                background: 'rgba(0,0,0,0.75)',
                border: '1px solid rgba(255,255,255,0.25)',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                cursor: 'pointer',
                zIndex: 3,
              }}
              aria-label="Edit avatar"
            >
              <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="white" strokeWidth="2">
                <path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7" />
                <path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z" />
              </svg>
            </button>
          </div>

          <div style={{ marginLeft: 16, marginBottom: 20 }}>
            <h1 style={{ fontSize: 22, fontWeight: 700, background: 'linear-gradient(135deg, var(--accent), var(--gold), var(--blue))', WebkitBackgroundClip: 'text', WebkitTextFillColor: 'transparent', backgroundClip: 'text' }}>
              {displayName}
            </h1>
            {username && (
              <p style={{ fontSize: 13, fontFamily: 'JetBrains Mono, monospace', color: 'var(--text-muted)', marginTop: 2 }}>
                {username}
              </p>
            )}
            <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginTop: 8 }}>
              <span style={{ fontSize: 11, fontFamily: 'JetBrains Mono, monospace', color: 'var(--text-muted)' }}>Joined 2026</span>
              <span style={{ color: 'var(--text-muted)' }}>•</span>
              <span style={{ display: 'flex', alignItems: 'center', gap: 3, fontSize: 11, fontFamily: 'JetBrains Mono, monospace', fontWeight: 600, color: 'var(--gold)' }}>
                <svg width="13" height="13" viewBox="0 0 24 24" fill="currentColor"><path d="M12 2.25l-3.53 7.24L2.25 13.5l7.24 3.53L12 21.75l3.53-7.24L21.75 13.5l-7.24-3.53L12 2.25z" /></svg>
                {streak}d streak
              </span>
              <span style={{ color: 'var(--text-muted)' }}>•</span>
              <span style={{ fontSize: 11, fontWeight: 600, color: rank.color }}>{rank.name} ({rank.title})</span>
            </div>
          </div>
        </div>
      </div>

      <div style={{ padding: '0 20px 16px' }}>
        {profile.bio ? (
          <p style={{ fontSize: 13, color: 'var(--text-secondary)', lineHeight: 1.5 }}>{profile.bio}</p>
        ) : (
          <p style={{ fontSize: 12, fontStyle: 'italic', color: 'var(--accent)', cursor: 'pointer' }} onClick={onEditProfile}>+ Add your anime quote or bio...</p>
        )}

        <div
          style={{
            marginTop: 10,
            padding: 10,
            background: 'var(--surface-elevated)',
            border: '1px solid var(--border)',
            borderRadius: 12,
            cursor: 'pointer',
          }}
          onClick={() => onNavigate('/profile/ascension')}
        >
          <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 6 }}>
            <span style={{ fontSize: 11, fontFamily: 'JetBrains Mono, monospace', fontWeight: 700, letterSpacing: '1px' }}>LEVEL {level}</span>
            <span style={{ fontSize: 11, fontFamily: 'JetBrains Mono, monospace', color: 'var(--text-muted)' }}>
              {ascension ? `${ascension.xpIntoCurrentLevel} / ${ascension.xpNeededForThisLevel} XP` : '0 / 100 XP'}
            </span>
          </div>
          <div style={{ height: 6, borderRadius: 3, background: 'rgba(255,255,255,0.1)', overflow: 'hidden' }}>
            <div
              style={{
                width: `${ascension?.percent || 0}%`,
                height: '100%',
                borderRadius: 3,
                background: 'linear-gradient(90deg, var(--accent), var(--red), var(--gold))',
                transition: 'width 0.5s ease-out',
              }}
            />
          </div>
        </div>

        <div style={{ display: 'flex', gap: 8, marginTop: 12 }}>
          <button className="btn-primary" onClick={onEditProfile} style={{ flex: 1 }}>
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" style={{ marginRight: 6, verticalAlign: 'middle' }}>
              <circle cx="12" cy="12" r="10" />
              <path d="M12 6v6l4 2" />
            </svg>
            Customize
          </button>
          <button className="btn-secondary" onClick={onEditBanner} style={{ flex: 1 }}>
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" style={{ marginRight: 6, verticalAlign: 'middle' }}>
              <rect x="2" y="3" width="20" height="14" rx="2" />
              <path d="M8 21h8M12 17v4" />
            </svg>
            Edit banner
          </button>
        </div>
      </div>
    </div>
  )
}