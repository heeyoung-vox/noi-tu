import { useEffect, useState } from 'react'
import { API_URL } from './api'

const RETRY_MS = 3000
const REQUEST_TIMEOUT_MS = 10000
const REASSURE_AFTER_S = 8
const RETRY_BUTTON_AFTER_S = 60

/** Resolves to the health `status`, or throws when the server is unreachable or answers without one. */
async function fetchHealth(signal: AbortSignal): Promise<string> {
  const response = await fetch(`${API_URL}/actuator/health`, { signal })
  const body: unknown = await response.json().catch(() => null)
  if (body && typeof body === 'object' && 'status' in body && typeof body.status === 'string') {
    return body.status
  }
  throw new Error(`HTTP ${response.status}`)
}

/** Full-page wait screen: polls the health endpoint until the server answers, then calls `onReady`. */
export function BootScreen({ onReady }: { onReady: (status: string) => void }) {
  const [seconds, setSeconds] = useState(0)
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const started = Date.now()
    const tick = setInterval(() => setSeconds(Math.floor((Date.now() - started) / 1000)), 1000)
    return () => clearInterval(tick)
  }, [])

  // `attempt` restarts the loop when the player presses "Thử lại".
  useEffect(() => {
    let stopped = false
    let controller: AbortController | null = null
    let timer: ReturnType<typeof setTimeout> | undefined

    const poll = async () => {
      controller?.abort()
      const current = new AbortController()
      controller = current
      const timeout = setTimeout(() => current.abort(), REQUEST_TIMEOUT_MS)
      try {
        const status = await fetchHealth(current.signal)
        if (!stopped) onReady(status)
        return
      } catch {
        // Asleep, paused or unreachable: try again below.
      } finally {
        clearTimeout(timeout)
      }
      if (!stopped) timer = setTimeout(() => void poll(), RETRY_MS)
    }
    void poll()

    return () => {
      stopped = true
      controller?.abort()
      clearTimeout(timer)
    }
  }, [onReady, attempt])

  return (
    <main className="page boot-page">
      <div className="boot-spinner" role="status" aria-label="Đang tải">
        <span />
        <span />
        <span />
      </div>
      <h1>Đang khởi động máy chủ…</h1>
      <p className="muted">Đã chờ {seconds} giây</p>
      {seconds >= REASSURE_AFTER_S && (
        <p className="muted">Máy chủ miễn phí cần chút thời gian để thức dậy, thường dưới một phút</p>
      )}
      {seconds >= RETRY_BUTTON_AFTER_S && (
        <button type="button" className="secondary" onClick={() => setAttempt((n) => n + 1)}>
          Thử lại
        </button>
      )}
    </main>
  )
}
