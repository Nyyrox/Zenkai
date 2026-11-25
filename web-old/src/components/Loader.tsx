export function Loader({ fullScreen = false, size = 24 }: { fullScreen?: boolean; size?: number }) {
  const style = fullScreen
    ? {
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        height: '100vh',
        width: '100%',
      }
    : {
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        width: '100%',
        padding: '40px',
      }

  return (
    <div style={style}>
      <div
        className="loader"
        style={{ width: size, height: size, borderWidth: size / 12 }}
        role="status"
        aria-label="Loading"
      />
    </div>
  )
}

export function Skeleton({ width, height, borderRadius = 8 }: { width: number | string; height: number | string; borderRadius?: number }) {
  return (
    <div
      style={{
        width,
        height,
        borderRadius,
        background: 'linear-gradient(90deg, var(--surface) 25%, var(--surface-elevated) 50%, var(--surface) 75%)',
        backgroundSize: '200% 100%',
        animation: 'shimmer 1.5s infinite',
      }}
    />
  )
}