import { Client } from '@stomp/stompjs'
import { useEffect, useLayoutEffect, useRef, useState, type FormEvent } from 'react'
import { WS_URL, type SignedInPlayer } from './api'
import { lastSyllable, rejectionText, useVisibleHeight, type Rejection } from './gameShared'
import { shareContent, shareResult } from './share'
import { WordTiles } from './WordTiles'
import { useVisibleReconnect } from './useVisibleReconnect'

type RoomPlayer = { id: string; nickname: string; out: boolean; away: boolean }

type RoomError = 'ROOM_NOT_FOUND' | 'ROOM_FULL' | 'ROOM_STARTED' | 'NOT_HOST' | 'NEED_MORE_PLAYERS'

/** What the server pushes after every change. code = null and status = null means "you are not in any room". */
type RoomView = {
  /** Per-room counter; a view older than the last applied one (same code) is dropped. 0 when code is null. */
  seq: number
  code: string | null
  status: 'LOBBY' | 'PLAYING' | 'FINISHED' | null
  hostId: string | null
  players: RoomPlayer[]
  chain: string[]
  currentPlayerId: string | null
  deadline: string
  serverTime: string
  winnerId: string | null
  rejection: Rejection | null
  error: RoomError | null
}

type Connection = 'connecting' | 'connected' | 'unauthorized'

/** The view plus who played each word (the server sends only the words), learned by watching the turns go by. */
type RoomState = { view: RoomView; authors: (string | undefined)[] }

const ERROR_TEXT: Record<RoomError, string> = {
  ROOM_NOT_FOUND: 'Không tìm thấy phòng này.',
  ROOM_FULL: 'Phòng đã đầy.',
  ROOM_STARTED: 'Phòng này đã bắt đầu chơi.',
  NOT_HOST: 'Chỉ chủ phòng mới làm được việc này.',
  NEED_MORE_PLAYERS: 'Cần ít nhất 2 người để bắt đầu.',
}

function nextState(previous: RoomState | null, view: RoomView): RoomState {
  const before = previous?.view
  let authors = previous?.authors ?? []
  const newGame = view.status === 'LOBBY' || (before?.status === 'FINISHED' && view.status === 'PLAYING')
  if (newGame || view.chain.length < (before?.chain.length ?? 0)) authors = []
  if (before && before.chain.length + 1 === view.chain.length && before.currentPlayerId) {
    authors = [...authors]
    authors[before.chain.length] = before.currentPlayerId
  }
  return { view, authors }
}

/**
 * A room game with friends. One STOMP connection for the whole life of the screen; the server owns the room and this
 * screen only draws the latest RoomView. `joinCode` null means "create a new room".
 */
export function RoomScreen({
  player,
  joinCode,
  resume = false,
  onExit,
}: {
  player: SignedInPlayer
  joinCode: string | null
  /** Already in a room (quick match): ask for its state instead of creating or joining. */
  resume?: boolean
  onExit: () => void
}) {
  const [connection, setConnection] = useState<Connection>('connecting')
  const [state, setState] = useState<RoomState | null>(null)
  const [endsAt, setEndsAt] = useState(0)
  const [turnMs, setTurnMs] = useState(1)
  const [now, setNow] = useState(() => Date.now())
  const [text, setText] = useState('')
  const [copied, setCopied] = useState(false)
  const [resultCopied, setResultCopied] = useState(false)
  const client = useRef<Client | null>(null)
  const chainEnd = useRef<HTMLLIElement | null>(null)
  const input = useRef<HTMLInputElement | null>(null)
  // The connection effect reads this, so a changed prop does not reconnect.
  const joinCodeRef = useRef(joinCode)
  const resumeRef = useRef(resume)
  const lastSeq = useRef<{ code: string | null; seq: number }>({ code: null, seq: 0 })
  useVisibleHeight()

  useEffect(() => {
    let started = false
    const stomp = new Client({
      brokerURL: WS_URL,
      connectHeaders: { Authorization: `Bearer ${player.token}` },
      heartbeatIncoming: 10_000,
      heartbeatOutgoing: 10_000,
      reconnectDelay: 2_000,
      onConnect: () => {
        setConnection('connected')
        stomp.subscribe('/user/queue/room', (message) => {
          const next = JSON.parse(message.body) as RoomView
          // Drop a view older than the one already applied for the same room.
          const last = lastSeq.current
          if (next.code !== null && last.code === next.code && next.seq < last.seq) return
          lastSeq.current = { code: next.code, seq: next.code === null ? 0 : next.seq }
          setState((previous) => nextState(previous, next))
          const left = Date.parse(next.deadline) - Date.parse(next.serverTime)
          if (Number.isFinite(left)) {
            setEndsAt(Date.now() + left)
            setTurnMs(Math.max(left, 1))
          }
          if (next.rejection === null) setText('')
        })
        // First connect: create or join. Reconnect: ask for the room we are in.
        if (started || resumeRef.current) {
          stomp.publish({ destination: '/app/room/state' })
        } else if (joinCodeRef.current) {
          stomp.publish({ destination: '/app/room/join', body: JSON.stringify({ code: joinCodeRef.current }) })
        } else {
          stomp.publish({ destination: '/app/room/create' })
        }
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
    // Closing the page or unmounting does not send "leave": the player stays in the room.
    return () => {
      client.current = null
      void stomp.deactivate()
    }
  }, [player.token])

  useVisibleReconnect(client, () => client.current?.publish({ destination: '/app/room/state' }))

  const view = state?.view ?? null
  const playing = view?.status === 'PLAYING'
  const myTurn = playing && view.currentPlayerId === player.id
  const chainLength = view?.chain.length ?? 0

  useEffect(() => {
    if (!playing) return
    const timer = setInterval(() => setNow(Date.now()), 100)
    return () => clearInterval(timer)
  }, [playing])

  useLayoutEffect(() => {
    chainEnd.current?.scrollIntoView({ block: 'end' })
  }, [chainLength])

  useEffect(() => {
    if (myTurn) input.current?.focus()
  }, [myTurn])

  function send(destination: string, body?: object) {
    client.current?.publish({ destination, body: body ? JSON.stringify(body) : undefined })
  }

  function leave() {
    send('/app/room/leave')
    onExit()
  }

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const word = text.trim()
    if (word && myTurn) send('/app/room/play', { text: word })
  }

  async function share(code: string) {
    const url = `${window.location.origin}/#room=${code}`
    if ((await shareContent({ text: `Vào phòng ${code} chơi Nối Từ với mình!`, url })) === 'copied') {
      setCopied(true)
      setTimeout(() => setCopied(false), 2000)
    }
  }

  async function shareGame(length: number, resultLine: string, lastWord?: string) {
    if ((await shareResult('room', length, { resultLine, lastWord })) === 'copied') {
      setResultCopied(true)
      setTimeout(() => setResultCopied(false), 2000)
    }
  }

  const nickname = (id: string | null | undefined) => view?.players.find((p) => p.id === id)?.nickname
  const isHost = view?.hostId === player.id
  const expected = lastSyllable(view?.chain.at(-1))
  const msLeft = Math.max(0, endsAt - now)
  const secondsLeft = Math.ceil(msLeft / 1000)
  const barShare = playing ? Math.min(1, msLeft / turnMs) : 0

  function tapSyllable() {
    if (!myTurn || !expected) return
    setText(`${expected} `)
    input.current?.focus()
  }

  const header = (
    <header className="game-header">
      <button type="button" className="link" onClick={leave}>
        ← Rời phòng
      </button>
      <span className="muted">
        {connection === 'connecting' ? 'Đang kết nối…' : view?.code ? `Phòng ${view.code}` : ''}
      </span>
    </header>
  )

  const lost = connection === 'connecting' && view !== null && (
    <p className="conn-banner" role="status">
      Mất kết nối, đang kết nối lại…
    </p>
  )

  const unauthorized = connection === 'unauthorized' && (
    <p className="down notice">Phiên đăng nhập đã hết hạn. Hãy thoát và đăng nhập lại.</p>
  )

  // Not in a room: the join failed, or the room is gone.
  if (view && (view.code === null || view.status === null)) {
    return (
      <section className="game">
        {header}
        <div className="room-empty">
          <p className="down">{view.error ? ERROR_TEXT[view.error] : 'Bạn không còn trong phòng nào.'}</p>
          <button type="button" onClick={onExit}>
            Về trang chính
          </button>
        </div>
      </section>
    )
  }

  if (!view || view.status === 'LOBBY') {
    return (
      <section className="game">
        {header}
        {lost}
        {unauthorized}
        <div className="room-lobby">
          {view ? (
            <>
              <p className="muted">Mã phòng</p>
              <p className="room-code" aria-label={`Mã phòng ${view.code}`}>
                {view.code}
              </p>
              <button type="button" onClick={() => view.code && void share(view.code)}>
                {copied ? 'Đã sao chép' : 'Chia sẻ'}
              </button>
              <ul className="room-lobby-players">
                {view.players.map((p) => (
                  <li key={p.id}>
                    <span>{p.nickname}</span>
                    {p.id === player.id && <span className="room-badge">Bạn</span>}
                    {p.id === view.hostId && <span className="room-badge">Chủ phòng</span>}
                    {p.away && <span className="room-away">Mất kết nối</span>}
                  </li>
                ))}
              </ul>
              {view.error && <p className="down">{ERROR_TEXT[view.error]}</p>}
              {isHost ? (
                <>
                  <button type="button" disabled={view.players.length < 2} onClick={() => send('/app/room/start')}>
                    Bắt đầu
                  </button>
                  {view.players.length < 2 && <p className="muted">Cần ít nhất 2 người để bắt đầu.</p>}
                </>
              ) : (
                <p className="muted">Đang chờ chủ phòng…</p>
              )}
            </>
          ) : (
            <p className="muted">Đang kết nối…</p>
          )}
        </div>
      </section>
    )
  }

  const winner = nickname(view.winnerId)
  const iWon = view.winnerId === player.id

  return (
    <section className="game">
      {header}
      <div
        className={`timer${barShare < 0.3 && barShare > 0 ? ' low' : ''}`}
        role="progressbar"
        aria-label="Thời gian còn lại"
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={Math.round(barShare * 100)}
      >
        <div className="timer-fill" style={{ transform: `scaleX(${barShare})` }} />
      </div>
      {lost}
      {unauthorized}

      <ul className="room-strip" aria-label="Người chơi">
        {view.players.map((p) => (
          <li
            key={p.id}
            className={`room-chip${p.id === view.currentPlayerId && playing ? ' room-turn' : ''}${p.out ? ' room-out' : ''}`}
          >
            {p.nickname}
            {p.id === player.id ? ' (bạn)' : ''}
            {p.away && <span className="room-away">Mất kết nối</span>}
          </li>
        ))}
      </ul>

      <ol className="chain" aria-live="polite">
        {view.chain.map((word, index) => {
          const author = state?.authors[index]
          const isMine = author === player.id
          const tappable = index === chainLength - 1 && myTurn
          return (
            <li key={`${index}-${word}`} className={isMine ? 'you' : 'room-other'}>
              <div className="room-msg">
                {nickname(author) && !isMine && <span className="room-author muted">{nickname(author)}</span>}
                <span className="bubble">
                  {tappable ? (
                    <span className="tiles">
                      {word.slice(0, word.length - (expected?.length ?? 0)).trim() && (
                        <WordTiles word={word.slice(0, word.length - (expected?.length ?? 0))} linkedIn={index > 0} />
                      )}
                      <button type="button" className="tile syllable" onClick={tapSyllable}>
                        {expected}
                      </button>
                    </span>
                  ) : (
                    <WordTiles word={word} linkedIn={index > 0} linkedOut={index < chainLength - 1} />
                  )}
                </span>
              </div>
            </li>
          )
        })}
        <li ref={chainEnd} aria-hidden="true" />
      </ol>

      {playing && !myTurn && (
        <p className="status muted">Đang đợi {nickname(view.currentPlayerId) ?? 'người chơi khác'}…</p>
      )}
      {view.rejection && <p className="status down">{rejectionText(view.rejection, expected)}</p>}
      {view.error && <p className="status down">{ERROR_TEXT[view.error]}</p>}

      {playing && (
        <form className="composer" onSubmit={onSubmit}>
          <p className="status">
            {myTurn ? (
              <>
                {expected ? (
                  <>
                    Bắt đầu bằng <strong>“{expected}”</strong>
                  </>
                ) : (
                  'Bạn đi trước: nhập từ bất kỳ'
                )}{' '}
                · <strong>{secondsLeft}</strong>s
              </>
            ) : (
              'Chưa đến lượt bạn'
            )}
          </p>
          <div className="row">
            <input
              ref={input}
              value={text}
              onChange={(event) => setText(event.target.value)}
              placeholder={myTurn ? (expected ? `${expected} …` : 'nhập từ bất kỳ') : ''}
              maxLength={60}
              disabled={!myTurn}
              autoComplete="off"
              autoCapitalize="none"
              autoCorrect="off"
              spellCheck={false}
              enterKeyHint="send"
              aria-label="Từ của bạn"
            />
            <button type="submit" disabled={!myTurn || !text.trim()}>
              Gửi
            </button>
          </div>
        </form>
      )}

      {view.status === 'FINISHED' && (
        <div className="game-result" role="dialog" aria-modal="true" aria-label="Kết quả">
          <div className="game-result-card">
            <h2 className={iWon ? 'up' : 'down'}>{iWon ? 'Bạn thắng!' : winner ? `${winner} thắng` : 'Hết ván'}</h2>
            <p>
              Chuỗi dài <strong>{chainLength}</strong> từ.
            </p>
            {view.error && <p className="down">{ERROR_TEXT[view.error]}</p>}
            {isHost ? (
              <button type="button" onClick={() => send('/app/room/start')}>
                Chơi lại
              </button>
            ) : (
              <p className="muted">Đang chờ chủ phòng…</p>
            )}
            <button type="button" onClick={() => void shareGame(chainLength, iWon ? 'Bạn thắng!' : winner ? `${winner} thắng` : 'Hết ván', view.chain.at(-1))}>
              {resultCopied ? 'Đã sao chép' : 'Chia sẻ kết quả'}
            </button>
            <button type="button" className="link" onClick={leave}>
              Rời phòng
            </button>
          </div>
        </div>
      )}
    </section>
  )
}
