import { cell } from '../cell'
import { supabase } from '../supabase'
import { toast } from '../toast'
import {
  calculateLevelFromXp,
  getHunterRank,
  DAILY_QUEST_TEMPLATES,
  WEEKLY_QUEST_TEMPLATES,
  ACHIEVEMENTS,
  PERK_UNLOCKS,
  type HunterRankTier,
  isFontUnlocked,
  isEffectUnlocked,
  isFrameUnlocked,
  isTitleUnlocked,
  isNameColorUnlocked,
} from './types'

export interface UserQuestProgress {
  questId: string
  progress: number
  target: number
  completed: boolean
  claimed: boolean
  periodKey: string
}

export interface LevelUpEvent {
  oldLevel: number
  newLevel: number
  oldRank: HunterRankTier
  newRank: HunterRankTier
  unlockedPerks: Array<{ title: string; description: string; badge: string }>
}

export interface AscensionState {
  userId?: string | null
  totalXp: number
  level: number
  streak: number
  longestStreak: number
  lastLoginDate: string | null
  lastSyncedAt: number
  equippedTitle: string
  equippedTextEffect: string
  equippedFontStyle: string
  equippedNameColor: string
  equippedFrame: string | null
  quests: Record<string, UserQuestProgress>
  achievements: string[] // unlocked achievement IDs
  pendingLevelUp: LevelUpEvent | null
  soundEnabled: boolean
}

const STORAGE_KEY = 'zk:ascension:v2'
try {
  localStorage.removeItem('zk:ascension:v1')
} catch {}

/**
 * Returns YYYY-MM-DD in the user's LOCAL timezone.
 * Each user's streak day changes at their own local midnight (00:00 local time)
 * instead of a fixed global time for all (e.g. 12 AM IST / UTC).
 */
export function getLocalDateString(date: Date = new Date()): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

export function getLocalYesterdayString(date: Date = new Date()): string {
  const d = new Date(date.getFullYear(), date.getMonth(), date.getDate() - 1)
  return getLocalDateString(d)
}

const TODAY = () => getLocalDateString()
const CURRENT_WEEK = () => {
  const d = new Date()
  const yearStart = new Date(d.getFullYear(), 0, 1)
  const weekNo = Math.ceil(((d.getTime() - yearStart.getTime()) / 86400000 + yearStart.getDay() + 1) / 7)
  return `${d.getFullYear()}-W${weekNo}`
}

const defaultState: AscensionState = {
  userId: null,
  totalXp: 0,
  level: 1,
  streak: 0,
  longestStreak: 0,
  lastLoginDate: null,
  lastSyncedAt: 0,
  equippedTitle: 'Otaku',
  equippedTextEffect: 'none',
  equippedFontStyle: 'default',
  equippedNameColor: 'default',
  equippedFrame: null,
  quests: {},
  achievements: [],
  pendingLevelUp: null,
  soundEnabled: true,
}

export const ascensionCell = cell<AscensionState>(STORAGE_KEY, defaultState)

// ----------------------------------------------------------------------------
// Internal Helper: Check & Trigger Level Up
// ----------------------------------------------------------------------------

function checkLevelUp(oldXp: number, newXp: number, _state?: AscensionState): LevelUpEvent | null {
  const oldLevel = calculateLevelFromXp(oldXp)
  const newLevel = calculateLevelFromXp(newXp)
  if (newLevel <= oldLevel) return null

  const oldRank = getHunterRank(oldLevel).tier
  const newRank = getHunterRank(newLevel).tier

  // Compute newly unlocked perks between oldLevel and newLevel
  const newPerks = PERK_UNLOCKS.filter((p) => p.level > oldLevel && p.level <= newLevel).map((p) => ({
    title: p.title,
    description: p.description,
    badge: p.badge,
  }))

  return {
    oldLevel,
    newLevel,
    oldRank,
    newRank,
    unlockedPerks: newPerks,
  }
}

// ----------------------------------------------------------------------------
// Quest Lifecycle Initialization
// ----------------------------------------------------------------------------

export function ensureActiveQuests(state: AscensionState): AscensionState {
  const today = TODAY()
  const currentWeek = CURRENT_WEEK()
  let modified = false
  const updatedQuests = { ...state.quests }

  // Daily quests
  for (const q of DAILY_QUEST_TEMPLATES) {
    const existing = updatedQuests[q.id]
    if (!existing || existing.periodKey !== today) {
      updatedQuests[q.id] = {
        questId: q.id,
        progress: 0,
        target: q.target,
        completed: false,
        claimed: false,
        periodKey: today,
      }
      modified = true
    }
  }

  // Weekly quests
  for (const q of WEEKLY_QUEST_TEMPLATES) {
    const existing = updatedQuests[q.id]
    if (!existing || existing.periodKey !== currentWeek) {
      updatedQuests[q.id] = {
        questId: q.id,
        progress: 0,
        target: q.target,
        completed: false,
        claimed: false,
        periodKey: currentWeek,
      }
      modified = true
    }
  }

  if (modified) {
    const nextState = { ...state, quests: updatedQuests }
    ascensionCell.set(nextState)
    return nextState
  }

  return state
}

// ----------------------------------------------------------------------------
// Public API Methods
// ----------------------------------------------------------------------------

export function sanitizeCosmeticsForLevel(state: AscensionState): AscensionState {
  let changed = false
  const updated = { ...state }

  if (!isTitleUnlocked(updated.equippedTitle, updated.level)) {
    updated.equippedTitle = 'Otaku'
    changed = true
  }
  if (!isFontUnlocked(updated.equippedFontStyle, updated.level)) {
    updated.equippedFontStyle = 'default'
    changed = true
  }
  if (!isEffectUnlocked(updated.equippedTextEffect, updated.level)) {
    updated.equippedTextEffect = 'none'
    changed = true
  }
  if (updated.equippedFrame && !isFrameUnlocked(updated.equippedFrame, updated.level)) {
    updated.equippedFrame = null
    changed = true
  }
  if (!isNameColorUnlocked(updated.equippedNameColor, updated.level)) {
    updated.equippedNameColor = 'default'
    changed = true
  }

  if (changed) {
    ascensionCell.set(updated)
    return updated
  }
  return state
}

export function getAscensionState(): AscensionState {
  const current = ensureActiveQuests(ascensionCell.get())
  return sanitizeCosmeticsForLevel(current)
}

export function subscribeAscension(listener: () => void): () => void {
  return ascensionCell.subscribe(listener)
}

export function dismissLevelUp() {
  const current = ascensionCell.get()
  ascensionCell.set({ ...current, pendingLevelUp: null })
}

export function setAscensionSound(enabled: boolean) {
  const current = ascensionCell.get()
  ascensionCell.set({ ...current, soundEnabled: enabled })
}

/** Set when cosmetics were equipped locally and haven't been uploaded yet; cleared after a successful upload. */
export const COSMETICS_DIRTY_KEY = 'zk:cos_dirty'

export function equipCosmetic(
  type: 'title' | 'effect' | 'font' | 'frame' | 'color',
  value: string | null,
  /** Pass false to skip the cloud upload (the caller uploads once afterwards). */
  upload = true,
): boolean {
  const current = ascensionCell.get()
  const level = current.level

  // Validate unlock requirement against current level
  if (value && value !== 'none' && value !== 'default' && value !== 'Otaku') {
    if (type === 'font' && !isFontUnlocked(value, level)) return false
    if (type === 'effect' && !isEffectUnlocked(value, level)) return false
    if (type === 'frame' && !isFrameUnlocked(value, level)) return false
    if (type === 'title' && !isTitleUnlocked(value, level)) return false
    if (type === 'color' && !isNameColorUnlocked(value, level)) return false
  }

  const updated = { ...current }
  if (type === 'title') updated.equippedTitle = value || 'Otaku'
  if (type === 'effect') updated.equippedTextEffect = value || 'none'
  if (type === 'font') updated.equippedFontStyle = value || 'default'
  if (type === 'frame') updated.equippedFrame = value
  if (type === 'color') updated.equippedNameColor = value || 'default'

  ascensionCell.set(updated)

  try { localStorage.setItem(COSMETICS_DIRTY_KEY, '1') } catch {}

  if (upload) void pushAscensionToCloud(updated)

  return true
}

// ----------------------------------------------------------------------------
// Milestone Cloud Push (Level Up, Promotions, Major Milestones)
// ----------------------------------------------------------------------------

/**
 * Push authoritative ascension progress (total_xp, level, streak, cosmetics) to Supabase.
 * Routine actions (watching episodes, reading chapters, daily check-in) stay in local data.
 * Cloud push occurs ONLY when:
 * 1. User levels up (levelUp !== null or newLevel > oldLevel)
 * 2. Hunter Rank tier promotes (e.g. E-Rank -> D-Rank)
 * 3. Major streak milestone is reached (7d, 30d)
 * 4. An achievement is unlocked
 * 5. User manually triggers Cloud & Sync
 */
const NO_FONT_COL = 'zk:no_font_col'

/**
 * Update the user's `profiles` row. Also stores the equipped font style so other members see it in chat;
 * if the database has no `equipped_font_style` column, the update is retried without it (and remembered).
 */
export async function updateProfileRow(userId: string, payload: Record<string, unknown>, fontStyle: string) {
  let skip = false
  try { skip = !!sessionStorage.getItem(NO_FONT_COL) } catch {}
  let res = await supabase.from('profiles').update(skip ? payload : { ...payload, equipped_font_style: fontStyle }).eq('id', userId)
  if (res.error && !skip && /equipped_font_style|42703|PGRST204/.test(`${res.error.message} ${res.error.code}`)) {
    try { sessionStorage.setItem(NO_FONT_COL, '1') } catch {} // per session, so it retries once the column is added
    res = await supabase.from('profiles').update(payload).eq('id', userId)
  }
  return res
}

export async function pushAscensionToCloud(customState?: AscensionState) {
  try {
    const { data: { session } } = await supabase.auth.getSession()
    if (!session?.user?.id) return

    const state = customState || ascensionCell.get()
    const { error } = await updateProfileRow(session.user.id, {
      total_xp: state.totalXp,
      level: state.level,
      login_streak: state.streak,
      last_login_date: state.lastLoginDate,
      equipped_title: state.equippedTitle,
      equipped_text_effect: state.equippedTextEffect,
      equipped_frame: state.equippedFrame,
      name_color: state.equippedNameColor,
    }, state.equippedFontStyle)
    if (!error) {
      try { localStorage.removeItem(COSMETICS_DIRTY_KEY) } catch {}
    }
  } catch (err) {
    console.warn('[Ascension] Cloud sync error:', err)
  }
}

// ----------------------------------------------------------------------------
// Core Activity Awarder
// ----------------------------------------------------------------------------

export async function recordProgressionActivity({
  action,
  xp,
  refId,
  periodKey,
}: {
  action: 'watch_episode' | 'watch_movie' | 'send_message' | 'read_manga_chapter' | 'read_novel_chapter' | 'daily_login' | 'streak_milestone' | 'add_watchlist' | 'watch_party'
  xp: number
  refId: string
  periodKey?: string
}): Promise<{ success: boolean; xpAwarded: number; leveledUp: boolean }> {
  let state = ensureActiveQuests(ascensionCell.get())
  const effectivePeriod = periodKey || (action === 'daily_login' ? TODAY() : 'permanent')
  const idempotencyKey = `zk:act:${action}:${refId}:${effectivePeriod}`

  // Check client idempotency to prevent spam
  if (sessionStorage.getItem(idempotencyKey) || localStorage.getItem(idempotencyKey)) {
    return { success: false, xpAwarded: 0, leveledUp: false }
  }

  // 1. Mark idempotency key locally
  try {
    localStorage.setItem(idempotencyKey, '1')
  } catch {}

  // Lifetime counters for achievements (history/reading lists are per-title and capped, so they can't count episodes/chapters)
  const kind = action === 'watch_episode' ? 'watch' : action === 'read_manga_chapter' ? 'manga' : action === 'read_novel_chapter' ? 'novel' : null
  if (kind) {
    try {
      const c = JSON.parse(localStorage.getItem('zk:ach-counts') || '{}')
      c[kind] = (Number(c[kind]) || 0) + 1
      localStorage.setItem('zk:ach-counts', JSON.stringify(c))
    } catch {}
  }

  const oldXp = state.totalXp
  const newXp = oldXp + xp
  const levelUp = checkLevelUp(oldXp, newXp, state)
  const newLevel = calculateLevelFromXp(newXp)

  // 2. Advance relevant quests
  const updatedQuests = { ...state.quests }
  const advanceQuest = (questId: string, amount: number = 1) => {
    const q = updatedQuests[questId]
    if (q && !q.completed) {
      const newProgress = Math.min(q.target, q.progress + amount)
      updatedQuests[questId] = {
        ...q,
        progress: newProgress,
        completed: newProgress >= q.target,
      }
    }
  }

  if (action === 'watch_episode' || action === 'watch_movie') {
    advanceQuest('daily_watch', 1)
    advanceQuest('weekly_watch_10', 1)
  } else if (action === 'read_manga_chapter') {
    advanceQuest('daily_manga', 1)
    advanceQuest('weekly_manga_10', 1)
  } else if (action === 'read_novel_chapter') {
    advanceQuest('daily_novel', 1)
    advanceQuest('weekly_novel_5', 1)
  } else if (action === 'daily_login') {
    advanceQuest('daily_login', 1)
  } else if (action === 'send_message') {
    advanceQuest('daily_community', 1)
    advanceQuest('weekly_community_5', 1)
  } else if (action === 'add_watchlist') {
    advanceQuest('daily_watchlist', 1)
  } else if (action === 'watch_party') {
    advanceQuest('daily_party', 1)
    advanceQuest('weekly_party_3', 1)
  }

  // 3. Update state in local reactive storage (instant zero-latency UX)
  const nextState: AscensionState = {
    ...state,
    totalXp: newXp,
    level: newLevel,
    quests: updatedQuests,
    pendingLevelUp: levelUp || state.pendingLevelUp,
  }

  ascensionCell.set(nextState)

  // 4. Check for newly unlocked achievements
  void checkAchievements(nextState)

  // 5. Keep in localdata; ONLY push to Supabase when a Level Up or big thing happens:
  // - Level Up (newLevel > state.level or levelUp !== null)
  // - Hunter Rank promotion (tier change)
  // - Major streak milestone (7-day, 30-day streak)
  const isMajorEvent =
    levelUp !== null ||
    newLevel > state.level ||
    action === 'streak_milestone' ||
    getHunterRank(newLevel).tier !== getHunterRank(state.level).tier

  if (isMajorEvent) {
    void pushAscensionToCloud(nextState)
  }

  const claimedXp = await autoClaimQuests()

  return {
    success: true,
    xpAwarded: xp + claimedXp,
    leveledUp: !!levelUp,
  }
}

const MSG_XP = 5
const MSG_DAILY_CAP = 10
let lastMsgPush = 0

/** +5 XP per chat message (10/day). Pushes to the cloud at most once a minute so the ranking stays fresh. */
export async function awardMessageXp(messageId: string, text: string) {
  if (text.trim().length < 3) return
  const key = `zk:msgxp:${TODAY()}`
  let n = 0
  try { n = Number(localStorage.getItem(key)) || 0 } catch {}
  if (n >= MSG_DAILY_CAP) return
  const r = await recordProgressionActivity({ action: 'send_message', xp: MSG_XP, refId: messageId })
  if (!r.success) return
  try { localStorage.setItem(key, String(n + 1)) } catch {}
  if (Date.now() - lastMsgPush > 60_000) {
    lastMsgPush = Date.now()
    void pushAscensionToCloud()
  }
}

/** Claims every finished-but-unclaimed quest. Loops because claiming a daily can complete the weekly one. */
export async function autoClaimQuests(): Promise<number> {
  let total = 0
  for (let i = 0; i < 5; i++) {
    const state = ensureActiveQuests(ascensionCell.get())
    const ready = Object.entries(state.quests).filter(([, q]) => q.completed && !q.claimed)
    if (!ready.length) break
    for (const [id] of ready) {
      const before = ascensionCell.get().totalXp
      if (await claimQuestReward(id)) total += ascensionCell.get().totalXp - before
    }
  }
  if (total > 0) toast(`Quest reward claimed: +${total} XP`)
  return total
}

// ----------------------------------------------------------------------------
// Quest Claiming
// ----------------------------------------------------------------------------

export async function claimQuestReward(questId: string): Promise<boolean> {
  const state = ensureActiveQuests(ascensionCell.get())
  const quest = state.quests[questId]
  if (!quest || !quest.completed || quest.claimed) return false

  // Find quest template for XP reward
  const template = [...DAILY_QUEST_TEMPLATES, ...WEEKLY_QUEST_TEMPLATES].find((q) => q.id === questId)
  const xpReward = template?.xpReward || 25

  const oldXp = state.totalXp
  const newXp = oldXp + xpReward
  const levelUp = checkLevelUp(oldXp, newXp, state)
  const newLevel = calculateLevelFromXp(newXp)

  const updatedQuests = {
    ...state.quests,
    [questId]: {
      ...quest,
      claimed: true,
    },
  }

  // If daily quest was claimed, increment weekly mission counter
  if (template?.type === 'daily') {
    const weeklyMissions = updatedQuests['weekly_quests_10']
    if (weeklyMissions && !weeklyMissions.completed) {
      const nextProgress = Math.min(weeklyMissions.target, weeklyMissions.progress + 1)
      updatedQuests['weekly_quests_10'] = {
        ...weeklyMissions,
        progress: nextProgress,
        completed: nextProgress >= weeklyMissions.target,
      }
    }
  }

  const nextState: AscensionState = {
    ...state,
    totalXp: newXp,
    level: newLevel,
    quests: updatedQuests,
    pendingLevelUp: levelUp || state.pendingLevelUp,
  }

  ascensionCell.set(nextState)

  // Push authoritative claim to Supabase
  try {
    const { data: { session } } = await supabase.auth.getSession()
    if (session?.user?.id) {
      void supabase.rpc('claim_user_quest', {
        p_quest_id: questId,
        p_period_key: quest.periodKey,
        p_xp_reward: xpReward,
        p_quest_type: template?.type || 'daily',
        p_title: template?.title || '',
        p_target: quest.target,
      })
      void pushAscensionToCloud(nextState)
    }
  } catch (err) {
    console.warn('[Ascension] Error pushing quest claim to cloud:', err)
  }

  return true
}

// ----------------------------------------------------------------------------
// Check & Unlock Permanent Achievements
// ----------------------------------------------------------------------------

export async function checkAchievements(customState?: AscensionState, silent: boolean = false) {
  const state = customState || ascensionCell.get()
  const unlocked = new Set(state.achievements)
  let newlyUnlockedXp = 0
  const newlyUnlockedIds: string[] = []

  // Check conditions
  const check = (achId: string, condition: boolean) => {
    if (condition && !unlocked.has(achId)) {
      const ach = ACHIEVEMENTS.find((a) => a.id === achId)
      if (ach) {
        unlocked.add(achId)
        newlyUnlockedIds.push(achId)
        newlyUnlockedXp += ach.xpReward
      }
    }
  }

  // Level milestones
  check('ach_rank_c', state.level >= 10)
  check('ach_rank_a', state.level >= 30)
  check('ach_rank_ss', state.level >= 50)
  check('ach_streak_7', state.streak >= 7)
  check('ach_streak_30', state.streak >= 30)

  // Check total watch count from localStorage
  try {
    const c = JSON.parse(localStorage.getItem('zk:ach-counts') || '{}')
    const titles = (k: string) => {
      const v = JSON.parse(localStorage.getItem(k) || '[]')
      return Array.isArray(v) ? v : []
    }
    const watch = Math.max(Number(c.watch) || 0, titles('zk:history').length, titles('zk:watch-history').length)
    const reading = titles('zk:reading:v1')
    const manga = Math.max(Number(c.manga) || 0, reading.filter((r: any) => r?.kind === 'manga').length)
    const novel = Math.max(Number(c.novel) || 0, reading.filter((r: any) => r?.kind === 'novel').length)
    check('ach_first_watch', watch >= 1)
    check('ach_episodes_25', watch >= 25)
    check('ach_episodes_100', watch >= 100)
    check('ach_episodes_500', watch >= 500)
    check('ach_first_manga', manga >= 1)
    check('ach_manga_100', manga >= 100)
    check('ach_first_novel', novel >= 1)
  } catch {}

  if (newlyUnlockedIds.length > 0) {
    const oldXp = state.totalXp
    const newXp = oldXp + (silent ? 0 : newlyUnlockedXp)
    const levelUp = checkLevelUp(oldXp, newXp, state)
    const newLevel = calculateLevelFromXp(newXp)

    const nextState: AscensionState = {
      ...state,
      totalXp: newXp,
      level: newLevel,
      achievements: Array.from(unlocked),
      pendingLevelUp: levelUp || state.pendingLevelUp,
    }

    ascensionCell.set(nextState)

    // Unlocking achievements is a big milestone: push authoritative state to Supabase
    void pushAscensionToCloud(nextState)

    // Sync to Supabase user_achievements table
    supabase.auth.getSession().then(({ data: { session } }) => {
      if (session?.user?.id) {
        const rows = newlyUnlockedIds.map((aId) => ({
          user_id: session.user.id,
          achievement_id: aId,
        }))
        void supabase.from('user_achievements').upsert(rows, { onConflict: 'user_id,achievement_id' })
      }
    }).catch(() => {})
  }
}

// ----------------------------------------------------------------------------
// Daily Login Streak Evaluator
// ----------------------------------------------------------------------------

export async function evaluateDailyLoginStreak() {
  const state = ensureActiveQuests(ascensionCell.get())
  const today = TODAY()
  if (state.lastLoginDate === today) return // already checked in today

  // 1. Authoritative Backend Check via Supabase RPC if signed in
  try {
    const { data: { session } } = await supabase.auth.getSession()
    if (session?.user?.id) {
      const { data: serverResult, error } = await supabase.rpc('check_daily_login_streak', {
        p_client_date: today,
      })

      if (!error && serverResult && serverResult.success) {
        const nextStreak = Number(serverResult.streak) || 1
        const updatedState: AscensionState = {
          ...state,
          streak: nextStreak,
          longestStreak: Math.max(state.longestStreak || 0, nextStreak),
          lastLoginDate: serverResult.last_login_date || today,
          totalXp: Number(serverResult.new_total_xp) || state.totalXp,
          level: Number(serverResult.new_level) || state.level,
        }
        ascensionCell.set(updatedState)
        return
      }
    }
  } catch (err) {
    console.warn('[Ascension] Backend streak check fallback:', err)
  }

  // 2. Client-side fallback if offline or guest
  const yesterday = getLocalYesterdayString()
  let newStreak = 1
  if (state.lastLoginDate === yesterday) {
    newStreak = (state.streak || 0) + 1
  }

  const newLongest = Math.max(state.longestStreak || 0, newStreak)

  // Update state with streak
  const updatedState: AscensionState = {
    ...state,
    streak: newStreak,
    longestStreak: newLongest,
    lastLoginDate: today,
  }
  ascensionCell.set(updatedState)

  // Award daily login XP (+20 XP)
  void recordProgressionActivity({
    action: 'daily_login',
    xp: 20,
    refId: today,
    periodKey: today,
  })

  // Streak milestone bonuses
  if (newStreak === 7) {
    void recordProgressionActivity({
      action: 'streak_milestone',
      xp: 100,
      refId: 'streak_7',
    })
  } else if (newStreak === 30) {
    void recordProgressionActivity({
      action: 'streak_milestone',
      xp: 500,
      refId: 'streak_30',
    })
  }

  // Push updated streak to cloud
  void pushAscensionToCloud(updatedState)
}

// ----------------------------------------------------------------------------
// Cloud Synchronization on Auth Login
// ----------------------------------------------------------------------------

export async function syncAscensionWithCloud(userId: string, force: boolean = false) {
  try {
    let state = ascensionCell.get()
    const now = Date.now()
    const THROTTLE_MS = 30 * 1000

    // If local state was bound to another account (or guest), wipe local state completely to prevent cross-account bleed
    const isDifferentUser = state.userId && state.userId !== userId
    if (isDifferentUser || !state.userId) {
      state = { ...defaultState, userId }
    }

    // Short 30s throttle to avoid duplicate calls within the same render cycle unless forced
    if (!force && !isDifferentUser && state.lastSyncedAt > 0 && now - state.lastSyncedAt < THROTTLE_MS) {
      return
    }

    const { data: profile } = await supabase
      .from('profiles')
      .select('*')
      .eq('id', userId)
      .maybeSingle()

    if (profile) {
      const cloudXp = Number(profile.total_xp) || 0
      const calculatedLevel = calculateLevelFromXp(cloudXp)

      const merged: AscensionState = sanitizeCosmeticsForLevel({
        ...state,
        userId,
        totalXp: cloudXp,
        level: calculatedLevel,
        streak: Number(profile.login_streak) || 0,
        lastLoginDate: profile.last_login_date || state.lastLoginDate,
        lastSyncedAt: now,
        equippedTitle:
          profile.equipped_title && profile.equipped_title !== 'Novice Hunter'
            ? profile.equipped_title
            : 'Otaku',
        equippedTextEffect:
          profile.equipped_text_effect && profile.equipped_text_effect !== 'none'
            ? profile.equipped_text_effect
            : 'none',
        equippedNameColor: profile.name_color || 'default',
        equippedFrame: profile.equipped_frame || null,
        equippedFontStyle: profile.equipped_font_style || state.equippedFontStyle,
      })

      // Pull authoritative quest states for today and current week from user_quests table
      const today = TODAY()
      const currentWeek = CURRENT_WEEK()
      try {
        const { data: cloudQuests } = await supabase
          .from('user_quests')
          .select('*')
          .eq('user_id', userId)
          .or(`period_key.eq.${today},period_key.eq.${currentWeek}`)

        if (cloudQuests && cloudQuests.length > 0) {
          const updatedQuests = { ...merged.quests }
          for (const cq of cloudQuests) {
            const existing = updatedQuests[cq.quest_id]
            updatedQuests[cq.quest_id] = {
              questId: cq.quest_id,
              progress: Math.max(existing?.progress || 0, Number(cq.progress) || 0),
              target: Number(cq.target) || existing?.target || 1,
              completed: Boolean(cq.completed) || (existing?.completed ?? false),
              claimed: Boolean(cq.claimed) || (existing?.claimed ?? false),
              periodKey: cq.period_key,
            }
          }
          merged.quests = updatedQuests
        }
      } catch (qErr) {
        console.warn('[Ascension] Error pulling cloud quests:', qErr)
      }

      ascensionCell.set(merged)
      await checkAchievements(merged, true)
      evaluateDailyLoginStreak()
    }
  } catch (err) {
    console.warn('[Ascension] Cloud sync error:', err)
  }
}

export function clearAscensionCache() {
  ascensionCell.set(defaultState)
  try {
    localStorage.removeItem(STORAGE_KEY)
  } catch {}
}
