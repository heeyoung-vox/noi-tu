import { useCallback, useEffect, useState } from 'react'
import './App.css'
import type { SignedInPlayer } from './api'
import { BootScreen } from './BootScreen'
import { GameScreen, type Difficulty } from './GameScreen'
import { HistoryScreen } from './HistoryScreen'
import { InstallButton } from './InstallButton'
import { captureInvite, clearInvite, getInvite } from './invite'
import { MatchScreen } from './MatchScreen'
import { PlayerBox } from './PlayerBox'
import { RoomScreen } from './RoomScreen'
import { WordCheck } from './WordCheck'

type Health =
  | { state: 'loading' }
  | { state: 'ok'; status: string }

function App() {
  const [health, setHealth] = useState<Health>({ state: 'loading' })
  const onHealth = useCallback((status: string) => setHealth({ state: 'ok', status }), [])
  const [room, setRoom] = useState<{ player: SignedInPlayer; code: string | null; resume?: boolean } | null>(null)
  const [matching, setMatching] = useState<SignedInPlayer | null>(null)
  const [invite, setInvite] = useState(getInvite)
  const [playing, setPlaying] = useState<{ player: SignedInPlayer; difficulty: Difficulty; mode?: 'daily' } | null>(null)
  const [history, setHistory] = useState<SignedInPlayer | null>(null)

  // Opening an invite link while the app is already open only changes the hash.
  useEffect(() => {
    const onHashChange = () => {
      captureInvite()
      setInvite(getInvite())
    }
    window.addEventListener('hashchange', onHashChange)
    return () => window.removeEventListener('hashchange', onHashChange)
  }, [])

  if (health.state === 'loading') return <BootScreen onReady={onHealth} />

  if (room) {
    return (
      <main className="page game-page">
        <RoomScreen player={room.player} joinCode={room.code} resume={room.resume} onExit={() => setRoom(null)} />
      </main>
    )
  }

  if (matching) {
    return (
      <main className="page game-page">
        <MatchScreen
          player={matching}
          onRoom={() => {
            setRoom({ player: matching, code: null, resume: true })
            setMatching(null)
          }}
          onBot={() => {
            setPlaying({ player: matching, difficulty: 'EASY' })
            setMatching(null)
          }}
          onExit={() => setMatching(null)}
        />
      </main>
    )
  }

  if (history) {
    return (
      <main className="page game-page">
        <HistoryScreen token={history.token} onExit={() => setHistory(null)} />
      </main>
    )
  }

  if (playing) {
    return (
      <main className="page game-page">
        <GameScreen
          player={playing.player}
          difficulty={playing.difficulty}
          mode={playing.mode === 'daily' ? 'daily' : 'solo'}
          onExit={() => setPlaying(null)}
        />
      </main>
    )
  }

  return (
    <main className="page home">
      <header className="home-head">
        <h1>
          <span className="tile">Nối</span> <span className="tile tile-link">Từ</span>
        </h1>
        <p className="server">
          Máy chủ: <span className={health.status === 'UP' ? 'up' : 'down'}>{health.status}</span>
        </p>
      </header>
      <InstallButton />
      <div className="home-grid">
      <PlayerBox
        invite={invite}
        onQuickMatch={setMatching}
        onDaily={(player) => setPlaying({ player, difficulty: 'EASY', mode: 'daily' })}
        onHistory={setHistory}
        onPlay={(player, difficulty) => setPlaying({ player, difficulty })}
        onRoom={(player, code) => {
          clearInvite()
          setInvite(null)
          setRoom({ player, code })
        }}
      />
      <WordCheck />
      </div>
    </main>
  )
}

export default App
