import { Client } from '@stomp/stompjs'
import { useEffect, useLayoutEffect, useRef, useState, type FormEvent } from 'react'
import { WS_URL, type SignedInPlayer } from './api'

type Reason = 'NOT_IN_DICTIONARY' | 'WRONG_START' | 'ALREADY_PLAYED' | 'NOT_YOUR_TURN' | 'TOO_LATE' | 'GAME_OVER'

/** What the server sends after every change (see SoloView.java). */
type SoloView = {
  chain: string[]
  turn: 'YOU' | 'BOT' | null
  deadline: string
  serverTime: string
  outcome: 'WON' | 'LOST' | null
  rejection: { text: string; reason: Reason } | null
}

type Connection = 'connecting' | 'connected' | 'unauthorized'

const lastSyllable = (word: string | undefined) => word?.split(' ').at(-1)

function rejectionText(rejection: NonNullable<SoloView['rejection']>, expected: string | undefined): string {
  const typed = `“${rejection.text}”`
  switch (rejection.reason) {
    case 'NOT_IN_DICTIONARY':
      return `${typed} không có trong từ điển.`
    case 'WRONG_START':
      return `${typed} phải bắt đầu bằng “${expected}”.`
    case 'ALREADY_PLAYED':
      return `${typed} đã được dùng trong ván này.`
    case 'NOT_YOUR_TURN':
      return 'Chưa đến lượt bạn.'
    case 'TOO_LATE':
      return 'Hết giờ rồi.'
    case 'GAME_OVER':
      return 'Ván đã kết thúc.'
  }
}

/**
 * Keeps the screen exactly as tall as the part of the page the player can see. On iPhone the on-screen keyboard
 * doesn't shrink `dvh` units, but it does shrink `visualViewport`, so the input stays above the keyboard.
 */
function useVisibleHeight() {
  useEffect(() => {
    const viewport = window.visualViewport
    if (!viewport) return
    const update = () => {
      document.documentElement.style.setProperty('--app-height', `${viewport.height}px`)
      // iOS may scroll the page behind the keyboard; put it back so the header stays in view.
      window.scrollTo(0, 0)
    }
    update()
    viewport.addEventListener('resize', update)
    viewport.addEventListener('scroll', update)
    return () => {
      viewport.removeEventListener('resize', update)
      viewport.removeEventListener('scroll', update)
      document.documentElement.style.removeProperty('--app-height')
    }
  }, [])
}

/** A solo game against the bot. The server decides everything; this screen only draws the latest SoloView. */
export function GameScreen({ player, onExit }: { player: SignedInPlayer; onExit: () => void }) {
  const [connection, setConnection] = useState<Connection>('connecting')
  const [view, setView] = useState<SoloView | null>(null)
  // When the current turn ends, on this phone's clock: now + (deadline - serverTime) when the view arrived.
  const [endsAt, setEndsAt] = useState(0)
  // How long the current turn lasts in total, so the bar can show the share that is left.
  const [turnMs, setTurnMs] = useState(1)
  const [now, setNow] = useState(() => Date.now())
  const [text, setText] = useState('')
  const client = useRef<Client | null>(null)
  const chainEnd = useRef<HTMLLIElement | null>(null)
  const input = useRef<HTMLInputElement | null>(null)
  useVisibleHeight()

  useEffect(() => {
    let started = false
    const stomp = new Client({
      brokerURL: WS_URL,
      // Browsers can't add headers to the WebSocket handshake, so the token travels in the STOMP CONNECT frame.
      connectHeaders: { Authorization: `Bearer ${player.token}` },
      heartbeatIncoming: 10_000,
      heartbeatOutgoing: 10_000,
      reconnectDelay: 2_000,
      onConnect: () => {
        setConnection('connected')
        // Subscriptions don't survive a reconnect, so subscribe on every connect.
        stomp.subscribe('/user/queue/solo', (message) => {
          const next = JSON.parse(message.body) as SoloView
          setView(next)
          const left = Date.parse(next.deadline) - Date.parse(next.serverTime)
          setEndsAt(Date.now() + left)
          setTurnMs(Math.max(left, 1))
          if (next.turn === 'BOT' && next.rejection === null) setText('')
        })
        // First connect: start a game. Reconnect: ask for the game we were in.
        stomp.publish({ destination: started ? '/app/solo/state' : '/app/solo/start' })
        started = true
      },
      onStompError: (frame) => {
        if (frame.headers.message?.startsWith('Unauthorized')) {
          setConnection('unauthorized')
          void stomp.deactivate()
        }
      },
      onWebSocketClose: () => {
        setConnection((current) => (current === 'unauthorized' ? current : 'connecting'))
      },
    })
    stomp.activate()
    client.current = stomp
    return () => {
      client.current = null
      void stomp.deactivate()
    }
  }, [player.token])

  // Redraw the countdown while a turn is running.
  const running = view?.turn != null
  useEffect(() => {
    if (!running) return
    const timer = setInterval(() => setNow(Date.now()), 100)
    return () => clearInterval(timer)
  }, [running])

  // Keep the newest word in view.
  const chainLength = view?.chain.length ?? 0
  useLayoutEffect(() => {
    chainEnd.current?.scrollIntoView({ block: 'end' })
  }, [chainLength])

  function send(destination: string, body?: object) {
    client.current?.publish({ destination, body: body ? JSON.stringify(body) : undefined })
  }

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const word = text.trim()
    if (word && view?.turn === 'YOU') send('/app/solo/play', { text: word })
  }

  const expected = lastSyllable(view?.chain.at(-1))
  const msLeft = Math.max(0, endsAt - now)
  const secondsLeft = Math.ceil(msLeft / 1000)
  const share = view?.turn === 'YOU' ? Math.min(1, msLeft / turnMs) : 0

  /** Tapping the last syllable of the bot's word starts your answer with it. */
  function tapSyllable() {
    if (view?.turn !== 'YOU' || !expected) return
    setText(`${expected} `)
    input.current?.focus()
  }

  const lastWord = view?.chain.at(-1)
  const mine = view ? view.chain.filter((_, index) => index % 2 === 1).length : 0

  return (
    <section className="game">
      <header className="game-header">
        <button type="button" className="link" onClick={onExit}>
          ← Thoát
        </button>
        <span className="muted">{connection === 'connecting' ? 'Đang kết nối…' : `${chainLength} từ`}</span>
      </header>

      <div
        className={`timer${share < 0.3 && share > 0 ? ' low' : ''}`}
        role="progressbar"
        aria-label="Thời gian còn lại"
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={Math.round(share * 100)}
      >
        <div className="timer-fill" style={{ transform: `scaleX(${share})` }} />
      </div>

      {connection === 'unauthorized' && (
        <p className="down notice">Phiên đăng nhập đã hết hạn. Hãy thoát và đăng nhập lại.</p>
      )}

      <ol className="chain" aria-live="polite">
        {view?.chain.map((word, index) => {
          const isBot = index % 2 === 0
          const tappable = index === chainLength - 1 && view.turn === 'YOU'
          return (
            <li key={word} className={isBot ? 'bot' : 'you'}>
              <span className="bubble">
                {tappable ? (
                  <>
                    {word.slice(0, word.length - (expected?.length ?? 0))}
                    <button type="button" className="syllable" onClick={tapSyllable}>
                      {expected}
                    </button>
                  </>
                ) : (
                  word
                )}
              </span>
            </li>
          )
        })}
        <li ref={chainEnd} aria-hidden="true" />
      </ol>

      {view?.turn === 'BOT' && <p className="status muted">Máy đang nghĩ…</p>}
      {view?.rejection && <p className="status down">{rejectionText(view.rejection, expected)}</p>}

      {view?.turn === 'YOU' && (
        <form className="composer" onSubmit={onSubmit}>
          <p className="status">
            Bắt đầu bằng <strong>“{expected}”</strong> · <strong>{secondsLeft}</strong>s
          </p>
          <div className="row">
            <input
              ref={input}
              value={text}
              onChange={(event) => setText(event.target.value)}
              placeholder={`${expected} …`}
              maxLength={60}
              autoFocus
              autoComplete="off"
              autoCapitalize="none"
              autoCorrect="off"
              spellCheck={false}
              enterKeyHint="send"
              aria-label="Từ của bạn"
            />
            <button type="submit" disabled={!text.trim()}>
              Gửi
            </button>
          </div>
        </form>
      )}

      {view?.outcome && (
        <div className="game-result" role="dialog" aria-modal="true" aria-label="Kết quả">
          <div className="game-result-card">
            <h2 className={view.outcome === 'WON' ? 'up' : 'down'}>
              {view.outcome === 'WON' ? 'Bạn thắng!' : 'Bạn thua'}
            </h2>
            <p>
              {view.outcome === 'WON' ? 'Máy không còn từ nào để nối.' : 'Bạn đã hết giờ.'} Bạn nối được{' '}
              <strong>{mine}</strong> từ, chuỗi dài <strong>{chainLength}</strong> từ.
            </p>
            {lastWord && <p className="muted">Từ cuối: {lastWord}</p>}
            <button type="button" onClick={() => send('/app/solo/start')}>
              Chơi lại
            </button>
            <button type="button" className="link" onClick={onExit}>
              Về trang chính
            </button>
          </div>
        </div>
      )}
    </section>
  )
}
