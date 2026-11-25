import { createClient, SupabaseClient, Session } from '@supabase/supabase-js'

const SUPABASE_URL = 'https://wcvazatblggnbnrguopj.supabase.co'
const SUPABASE_ANON_KEY = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6IndjdmF6YXRibGdnbmJucmd1b3BqIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTI1MDIwNDYsImV4cCI6MjEwODA3ODA0Nn0.RaySQctuclhida6PinKXXCDSFeRwN_N7PzkbyGwugqk'

export const supabase: SupabaseClient = createClient(SUPABASE_URL, SUPABASE_ANON_KEY, {
  auth: {
    flowType: 'pkce',
    detectSessionInUrl: false,
    persistSession: false,
    autoRefreshToken: true,
  },
})

export async function initializeSessionFromAndroid(tokens: {
  access_token: string
  refresh_token: string
  expires_at?: number
}): Promise<{ success: boolean; error?: string }> {
  try {
    const { data, error } = await supabase.auth.setSession({
      access_token: tokens.access_token,
      refresh_token: tokens.refresh_token,
    })

    if (error) {
      console.error('[Supabase] setSession error:', error.message)
      return { success: false, error: error.message }
    }

    if (!data.session) {
      return { success: false, error: 'No session returned' }
    }

    console.log('[Supabase] Session restored from Android tokens')
    return { success: true }
  } catch (e) {
    const msg = e instanceof Error ? e.message : 'Unknown error'
    console.error('[Supabase] setSession exception:', msg)
    return { success: false, error: msg }
  }
}

export function getCurrentSession(): Session | null {
  return supabase.auth.getSession().then(({ data }) => data.session).catch(() => null)
}

export function onAuthStateChange(callback: (session: Session | null) => void) {
  return supabase.auth.onAuthStateChange((_event, session) => {
    callback(session)
  })
}

export async function signOut(): Promise<void> {
  await supabase.auth.signOut()
}