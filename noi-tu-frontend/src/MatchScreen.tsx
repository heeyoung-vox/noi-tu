import { Client } from '@stomp/stompjs'
import { useEffect, useRef, useState } from 'react'
import { WS_URL, type SignedInPlayer } from './api'
import { useVisibleHeight } from './gameShared'
import { useVisibleReconnect } from './useVisibleReconnect'

type MatchView = { status: 'SEARCHING' | 'MATCHED_ROOM' | 'MATCHED_BOT' | 'IDLE' }

/** Quick match: waits for the server to pair us with a player (or a bot after 10 s), then hands over to the right screen. */
export function MatchScreen({
  player,
  onRoom,
  onBot,
  onExit,
}: {
  player: SignedInPlayer
  onRoom: () => void
  onBot: () => void
  onExit: () => void
}) {
  const [lost, setLost] = useState(false)
  const [unauthorized, setUnauthorized] = useState(false)
  const [seconds, setSeconds] = useState(0)
  const client = useRef<Client | null>(null)
  const callbacks = useRef({ onRoom, onBot })
  useEffect(() => {
    callbacks.current = { onRoom, onBot }
  }, [onRoom, onBot])
  useVisibleHeight()

  useEffect(() => {
    let started = false
    let finished = false
    const stomp = new Client({
      brokerURL: WS_URL,
      connectHeaders: { Authorization: `Bearer ${player.token}` },
      heartbeatIncoming: 10_000,
      heartbeatOutgoing: 10_000,
      reconnectDelay: 2_000,
      onConnect: () => {
        setLost(false)
        stomp.subscribe('/user/queue/match', (message) => {
          if (finished) return
          const { status } = JSON.parse(message.body) as MatchView
          if (status === 'MATCHED_ROOM' || status === 'MATCHED_BOT') {
            finished = true
            // Close this connection before the next screen opens its own.
            void stomp.deactivate()
            if (status === 'MATCHED_ROOM') callbacks.current.onRoom()
            else callbacks.current.onBot()
          } else if (status === 'IDLE') {
            // The server forgot us (e.g. the connection dropped for long): search again.
            stomp.publish({ destination: '/app/match/join' })
          }
        })
        stomp.publish({ destination: started ? '/app/match/state' : '/app/match/join' })
        started = true
      },
      onStompError: (frame) => {
        if (frame.headers.message?.startsWith('Unauthorized')) {
          setUnauthorized(true)
          void stomp.deactivate()
        }
      },
      onWebSocketClose: () => setLost(true),
    })
    stomp.activate()
    client.current = stomp
    return () => {
      client.current = null
      void stomp.deactivate()
    }
  }, [player.token])

  useVisibleReconnect(client, () => client.current?.publish({ destination: '/app/match/state' }))

  useEffect(() => {
    const timer = setInterval(() => setSeconds((s) => s + 1), 1000)
    return () => clearInterval(timer)
  }, [])

  function cancel() {
    client.current?.publish({ destination: '/app/match/cancel' })
    onExit()
  }

  return (
    <section className="game">
      <header className="game-header">
        <span />
        <span className="muted">Chơi nhanh</span>
      </header>
      {lost && !unauthorized && (
        <p className="conn-banner" role="status">
          Mất kết nối, đang kết nối lại…
        </p>
      )}
      {unauthorized && <p className="down notice">Phiên đăng nhập đã hết hạn. Hãy thoát và đăng nhập lại.</p>}
      <div className="match-box">
        <p className="match-title">Đang tìm đối thủ…</p>
        <p className="match-seconds" aria-live="off">
          {seconds}s
        </p>
        <button type="button" className="secondary" onClick={cancel}>
          Hủy
        </button>
      </div>
    </section>
  )
}
