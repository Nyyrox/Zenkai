import { Download, Monitor } from 'lucide-react'
import { LATEST_URL, WINDOWS_RELEASES_URL, formatBytes } from '../lib/app'
import { cn } from '../lib/utils'
import { useAppRelease } from '../services/release'

interface ButtonConfig {
  label: string
  href: string
  external: boolean
  version?: string
  size?: string
  variant?: 'primary' | 'secondary'
  icon: typeof Download
  className?: string
  large?: boolean
}

function ReleaseDownloadButton({
  label,
  href,
  external,
  version,
  size,
  variant = 'primary',
  icon: Icon,
  className,
  large = false,
}: ButtonConfig) {
  return (
    <a
      href={href}
      {...(external ? { target: '_blank' } : {})}
      rel="noopener noreferrer"
      className={cn(
        'inline-flex items-center gap-2.5 rounded-full font-semibold transition active:scale-95',
        variant === 'primary'
          ? 'bg-accent text-accent-fg shadow-[0_14px_40px_-14px_var(--accent)] hover:brightness-110'
          : 'border border-border bg-card/80 text-foreground backdrop-blur hover:bg-foreground hover:text-background',
        large ? 'h-16 px-8 text-base' : 'h-14 px-7 text-[15px]',
        className,
      )}
    >
      <Icon className={large ? 'size-6' : 'size-5'} />
      {label}
      {version && (
        <span
          className={cn(
            'inline-flex items-center gap-2 rounded-full px-2.5 py-1 text-xs font-medium',
            variant === 'primary' ? 'bg-black/20' : 'bg-foreground/10',
          )}
        >
          v{version}
          {size && (
            <>
              <span aria-hidden className={cn('h-3 w-px', variant === 'primary' ? 'bg-white/40' : 'bg-current/30')} />
              {size}
            </>
          )}
        </span>
      )}
    </a>
  )
}

/** Direct Android APK download button synced from Nyyrox/Zenkai releases. */
export function ApkButton({ className, large = false }: { className?: string; large?: boolean }) {
  const { data } = useAppRelease()
  const rel = data?.latest
  const apk = rel?.primary ?? null
  return (
    <ReleaseDownloadButton
      label="Download APK"
      href={apk?.url ?? LATEST_URL}
      external={!apk}
      version={rel?.version}
      size={apk ? formatBytes(apk.size) : ''}
      variant="primary"
      icon={Download}
      className={className}
      large={large}
    />
  )
}

/** Direct Windows Desktop (.exe) download button synced from Nyyrox/Zenkai win-v* releases. */
export function WindowsButton({
  className,
  large = false,
  variant = 'secondary',
}: {
  className?: string
  large?: boolean
  variant?: 'primary' | 'secondary'
}) {
  const { data } = useAppRelease()
  const rel = data?.windowsLatest
  const win = rel?.windowsPrimary ?? null
  return (
    <ReleaseDownloadButton
      label="Download Windows"
      href={win?.url ?? WINDOWS_RELEASES_URL}
      external={!win}
      version={rel?.version}
      size={win ? formatBytes(win.size) : ''}
      variant={variant}
      icon={Monitor}
      className={className}
      large={large}
    />
  )
}
