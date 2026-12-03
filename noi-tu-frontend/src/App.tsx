import { useEffect, useState } from 'react'
import './App.css'
import { API_URL, type SignedInPlayer } from './api'
import { GameScreen } from './GameScreen'
import { PlayerBox } from './PlayerBox'
import { WordCheck } from './WordCheck'

type Health =
  | { state: 'loading' }
  | { state: 'ok'; status: string }
  | { state: 'error'; message: string }

async function fetchHealth(signal: AbortSignal): Promise<string> {
  const response = await fetch(`${API_URL}/actuator/health`, { signal })
  const body: unknown = await response.json().catch(() => null)
  if (body && typeof body === 'object' && 'status' in body && typeof body.status === 'string') {
    return body.status
  }
  throw new Error(`HTTP ${response.status}`)
}

function App() {
  const [health, setHealth] = useState<Health>({ state: 'loading' })
  const [playing, setPlaying] = useState<SignedInPlayer | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    fetchHealth(controller.signal)
      .then((status) => setHealth({ state: 'ok', status }))
      .catch((error: unknown) => {
        if (controller.signal.aborted) return
        const message = error instanceof Error ? error.message : String(error)
        setHealth({ state: 'error', message })
      })
    return () => controller.abort()
  }, [])

  if (playing) {
    return (
      <main className="page game-page">
        <GameScreen player={playing} onExit={() => setPlaying(null)} />
      </main>
    )
  }

  return (
    <main className="page">
      <h1>Nối Từ</h1>
      <p className="server">
        Máy chủ:{' '}
        {health.state === 'loading' && <span className="muted">đang kết nối…</span>}
        {health.state === 'ok' && (
          <span className={health.status === 'UP' ? 'up' : 'down'}>{health.status}</span>
        )}
        {health.state === 'error' && (
          <span className="down">không kết nối được ({health.message})</span>
        )}
      </p>
      <PlayerBox onPlay={setPlaying} />
      <WordCheck />
    </main>
  )
}

export default App
