import { useEffect, useMemo, useRef, useState } from 'react'
import { AnimatePresence, motion } from 'framer-motion'
import { Check, Search, Server } from 'lucide-react'
import { cn } from '../lib/utils'
import { SERVERS } from '../lib/servers'

export interface ServerOpt {
  id: string
  name: string
  /** muted second line, e.g. "Zenkai player" */
  label: string
  /** small badges next to the name, e.g. ["SUB", "DUB"] */
  tags?: string[]
}

/** Weak device (<= 4 GB RAM or <= 4 cores): the player drops backdrop blur and uses a slightly slower, cheaper tween. */
export const LITE = typeof navigator !== 'undefined' && (((navigator as { deviceMemory?: number }).deviceMemory ?? 8) <= 4 || (navigator.hardwareConcurrency ?? 8) <= 4)
export const SPRING = (LITE ? { type: 'tween', duration: 0.42, ease: 'easeOut' } : { type: 'spring', stiffness: 270, damping: 30 }) as { type: 'spring'; stiffness: number; damping: number }
/** Same-shape radius strings (8 px values) so every step interpolates instead of snapping. */
const r = (n: number) => `${n}px ${n}px ${n}px ${n}px / ${n}px ${n}px ${n}px ${n}px`
/** circle -> lopsided blob -> rounded rectangle; shared with CinePlayer popups */
export const blob = (from: number) => [r(from), '46px 18px 40px 24px / 26px 44px 20px 40px', r(24)]
export const BLOB_T = { duration: 0.6, times: [0, 0.45, 1], ease: 'easeOut' as const }

/** A circle button that morphs into the dark glass server card (circle -> rounded rectangle), then lists the servers. */
/** Popup width + font follow the screen's smaller side (phone portrait ~260px, desktop ~360px). */
function useScale() {
  const calc = () => {
    const v = typeof window === 'undefined' ? 720 : Math.min(window.innerWidth, window.innerHeight)
    const w = Math.round(Math.min(370, Math.max(260, 0.1 * v + 240)))
    return { w, f: Math.round(Math.min(16, Math.max(13, 0.4 * v / 30 + 4)) * 10) / 10 }
  }
  const [sc, setSc] = useState(calc)
  useEffect(() => {
    const on = () => setSc(calc())
    window.addEventListener('resize', on)
    return () => window.removeEventListener('resize', on)
  }, [])
  return sc
}

export function ServerPopup({ servers, value, onPick }: { servers: ServerOpt[]; value: string; onPick: (id: string) => void }) {
  const [open, setOpen] = useState(false)
  const [query, setQuery] = useState('')
  const box = useRef<HTMLDivElement>(null)
  const { w, f } = useScale()
  const cur =
    servers.find((s) => s.id === value) ??
    SERVERS.find((s) => s.id === value) ??
    servers[0] ??
    SERVERS[0]

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase()
    if (!q) return servers
    return servers.filter(
      (s) =>
        s.name.toLowerCase().includes(q) ||
        s.label.toLowerCase().includes(q) ||
        s.tags?.some((t) => t.toLowerCase().includes(q)),
    )
  }, [servers, query])

  useEffect(() => {
    if (!open) {
      setQuery('')
      return
    }
    const key = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false)
    const down = (e: PointerEvent) => !box.current?.contains(e.target as Node) && setOpen(false)
    window.addEventListener('keydown', key)
    window.addEventListener('pointerdown', down)
    return () => {
      window.removeEventListener('keydown', key)
      window.removeEventListener('pointerdown', down)
    }
  }, [open])

  return (
    <div ref={box} className="relative flex h-11 items-center gap-3">
      <span className="size-11 shrink-0" />
      <span className={cn('leading-tight transition-opacity', open && 'invisible opacity-0')}>
        <span className="block text-[10px] font-semibold uppercase tracking-[0.18em] text-muted">
          Server ({servers.length})
        </span>
        <span className="block text-sm font-semibold">{cur?.name ?? 'Choose'}</span>
      </span>

      <motion.div
        initial={false}
        animate={{ width: open ? w : 44, height: open ? 'auto' : 44, borderRadius: open ? blob(22) : r(22) }}
        transition={{ ...SPRING, borderRadius: open ? BLOB_T : { duration: 0.3 } }}
        style={{ minHeight: 44, maxWidth: 'calc(100vw - 1.5rem)', fontSize: f }}
        className="absolute left-0 top-0 z-40 overflow-hidden border border-white/10 bg-neutral-900/95 shadow-2xl shadow-black/60 backdrop-blur-md"
      >
        <button
          type="button"
          aria-expanded={open}
          aria-label={open ? 'Close servers' : 'Choose server'}
          onClick={() => setOpen((o) => !o)}
          className="flex h-11 w-full items-center gap-3 pr-3 text-left"
        >
          <span className="grid size-11 shrink-0 place-items-center text-accent">
            <Server className="size-[18px]" />
          </span>
          {open && (
            <span className="flex flex-1 items-center justify-between text-[.85em] font-bold uppercase tracking-[0.18em] text-neutral-300">
              <span>Servers</span>
              <span className="rounded-full bg-white/10 px-2 py-0.5 text-[10px] tracking-normal text-neutral-300">
                {servers.length}
              </span>
            </span>
          )}
        </button>

        <AnimatePresence>
          {open && (
            <motion.div initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0, transition: { duration: 0.08 } }}>
              {servers.length > 6 && (
                <div className="px-2.5 pb-2">
                  <div className="flex items-center gap-2 rounded-xl border border-white/10 bg-black/40 px-2.5 py-1.5">
                    <Search className="size-3.5 shrink-0 text-neutral-400" />
                    <input
                      value={query}
                      onChange={(e) => setQuery(e.target.value)}
                      placeholder="Filter servers or CS3..."
                      className="min-w-0 flex-1 bg-transparent text-xs text-white placeholder:text-neutral-500 focus:outline-none"
                    />
                  </div>
                </div>
              )}
              <ul
                role="listbox"
                className="max-h-[52vh] space-y-0.5 overflow-y-auto overscroll-contain p-1.5 pt-0"
              >
                {filtered.length === 0 ? (
                  <li className="px-3 py-4 text-center text-xs text-neutral-400">
                    No server matched &ldquo;{query}&rdquo;
                  </li>
                ) : (
                  filtered.map((s, i) => {
                    const active = s.id === value
                    return (
                      <motion.li
                        key={s.id}
                        role="option"
                        aria-selected={active}
                        initial={{ opacity: 0, y: 6 }}
                        animate={{ opacity: 1, y: 0 }}
                        transition={{ delay: Math.min(i, 6) * 0.015 }}
                      >
                        <button
                          type="button"
                          onClick={() => {
                            setOpen(false)
                            if (!active) onPick(s.id)
                          }}
                          className={cn(
                            'flex w-full items-center gap-3 rounded-xl px-3 py-2 text-left transition-colors',
                            active ? 'bg-white/10' : 'hover:bg-white/5',
                          )}
                        >
                          <span className="min-w-0 flex-1">
                            <span className="flex flex-wrap items-center gap-1.5">
                              <span className="truncate text-[0.95em] font-bold text-white">{s.name}</span>
                              {s.tags?.map((t) => (
                                <span
                                  key={t}
                                  className="rounded border border-white/15 bg-white/5 px-1.5 text-[9px] font-bold uppercase leading-4 text-neutral-300"
                                >
                                  {t}
                                </span>
                              ))}
                            </span>
                            {s.label && (
                              <span className="block truncate text-[.78em] text-neutral-400">{s.label}</span>
                            )}
                          </span>
                          {active && <Check className="size-4 shrink-0 text-accent" />}
                        </button>
                      </motion.li>
                    )
                  })
                )}
              </ul>
            </motion.div>
          )}
        </AnimatePresence>
      </motion.div>
    </div>
  )
}
