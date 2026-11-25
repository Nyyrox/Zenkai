export interface CloudProfile {
  id: string
  display_name?: string | null
  username?: string | null
  bio?: string | null
  avatar_url?: string | null
  banner_url?: string | null
  frame?: string | null
  total_xp?: number
  level?: number
  streak_count?: number
  equipped_title?: string | null
  equipped_text_effect?: string | null
  equipped_font_style?: string | null
  name_color?: string | null
  is_watchlist_private?: boolean
  created_at?: string | null
  updated_at?: string | null
}

export interface AscensionData {
  level: number
  xp: number
  xpIntoCurrentLevel: number
  xpNeededForThisLevel: number
  percent: number
  rank: HunterRank
}

export interface HunterRank {
  name: string
  title: string
  color: string
  minLevel: number
  maxLevel: number
  icon: string
}

export interface WatchTogetherRoom {
  id: string
  name: string
  host_id: string
  host_name: string
  host_avatar: string
  anime_id: number
  anime_title: string
  anime_cover: string
  episode: number
  provider_id: string
  is_playing: boolean
  position_ms: number
  room_code: string
  members: WatchTogetherMember[]
}

export interface WatchTogetherMember {
  user_id: string
  username: string
  display_name: string
  avatar_url: string
  is_host: boolean
}

export interface SessionTokens {
  access_token: string
  refresh_token: string
  expires_at?: number
  user_id?: string
}