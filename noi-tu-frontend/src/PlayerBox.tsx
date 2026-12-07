import { useEffect, useState, type FormEvent } from 'react'
import { DailyCard } from './DailyCard'
import type { Difficulty } from './GameScreen'
import { Leaderboard } from './Leaderboard'
import {
  createGuest,
  fetchMe,
  linkLogin,
  providerSignInUrl,
  redeemLoginCode,
  signOut,
  type CurrentPlayer,
  type LinkConflict,
  type Provider,
  type SignedInPlayer,
} from './api'

const STORAGE_KEY = 'noitu.player'
const INTENT_KEY = 'noitu.loginIntent'
const MIN_LENGTH = 2
const MAX_LENGTH = 20
// Facebook is built but off until the Meta app exists (see application-facebook.properties).
const PROVIDERS: Provider[] = ['google']
const PROVIDER_NAMES: Record<string, string> = { google: 'Google', facebook: 'Facebook', tiktok: 'TikTok' }
const EXPIRED = 'Phiên đăng nhập đã hết hạn. Hãy thử lại.'

function loadPlayer(): SignedInPlayer | null {
  try {
    const saved = localStorage.getItem(STORAGE_KEY)
    return saved ? (JSON.parse(saved) as SignedInPlayer) : null
  } catch {
    return null
  }
}

function savePlayer(player: SignedInPlayer | null) {
  try {
    if (player) localStorage.setItem(STORAGE_KEY, JSON.stringify(player))
    else localStorage.removeItem(STORAGE_KEY)
  } catch {
    // Private mode or blocked storage: the player just won't survive a reload.
  }
}

/** Goes to the provider, remembering (for this tab only) that the account should be added to the current guest. */
function startSavingGuest(provider: Provider) {
  try {
    sessionStorage.setItem(INTENT_KEY, 'link')
  } catch {
    // Without storage it comes back as a plain sign-in, which still works.
  }
  window.location.assign(providerSignInUrl(provider))
}

function takeSaveGuestIntent(): boolean {
  try {
    const intent = sessionStorage.getItem(INTENT_KEY)
    sessionStorage.removeItem(INTENT_KEY)
    return intent === 'link'
  } catch {
    return false
  }
}

type ProviderLogin =
  | { kind: 'signedIn'; player: SignedInPlayer }
  | { kind: 'linked' }
  | { kind: 'conflict'; conflict: LinkConflict }
  | { kind: 'error'; message: string }
  | null

/**
 * After Google or Facebook, the backend sends the browser to `/#login=<one-time code>` (or `/#login-error`). The code
 * stands for a verified provider account. This page decides what it means: save the current guest with it, or sign in with it.
 * Runs once when the page loads, outside React, so React's development double-render can't spend the code twice.
 */
async function finishProviderLogin(): Promise<ProviderLogin> {
  const hash = window.location.hash
  if (!hash.startsWith('#login')) return null
  history.replaceState(null, '', window.location.pathname + window.location.search)
  const savingGuest = takeSaveGuestIntent()
  const code = new URLSearchParams(hash.slice(1)).get('login')
  if (!code) return { kind: 'error', message: 'Đăng nhập không thành công. Hãy thử lại.' }
  try {
    const current = loadPlayer()
    if (savingGuest && current) {
      const result = await linkLogin(current.token, code)
      return 'conflict' in result ? { kind: 'conflict', conflict: result.conflict } : { kind: 'linked' }
    }
    return { kind: 'signedIn', player: await redeemLoginCode(code) }
  } catch {
    return { kind: 'error', message: EXPIRED }
  }
}

const providerLogin = finishProviderLogin()

export function PlayerBox({
  invite,
  onPlay,
  onRoom,
  onQuickMatch,
  onDaily,
  onHistory,
}: {
  invite: string | null
  onPlay: (player: SignedInPlayer, difficulty: Difficulty) => void
  /** code = null creates a new room, otherwise joins that room. */
  onRoom: (player: SignedInPlayer, code: string | null) => void
  onQuickMatch: (player: SignedInPlayer) => void
  onDaily: (player: SignedInPlayer) => void
  onHistory: (player: SignedInPlayer) => void
}) {
  const [player, setPlayer] = useState<SignedInPlayer | null>(loadPlayer)
  const [profile, setProfile] = useState<CurrentPlayer | null>(null)
  const [conflict, setConflict] = useState<LinkConflict | null>(null)
  const [nickname, setNickname] = useState('')
  const [saving, setSaving] = useState(false)
  const [notice, setNotice] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [roomCode, setRoomCode] = useState('')

  function switchPlayer(next: SignedInPlayer | null) {
    savePlayer(next)
    setPlayer(next)
    setProfile(null)
    setConflict(null)
  }

  useEffect(() => {
    let active = true
    providerLogin.then((result) => {
      if (!active || !result) return
      switch (result.kind) {
        case 'signedIn':
          savePlayer(result.player)
          setPlayer(result.player)
          break
        case 'linked':
          setNotice('Đã lưu tài khoản: giờ bạn có thể đăng nhập lại trên mọi thiết bị.')
          break
        case 'conflict':
          setConflict(result.conflict)
          break
        case 'error':
          setError(result.message)
      }
    })
    return () => {
      active = false
    }
  }, [])

  // Who we are, and a check that the saved token still works. Waits for any provider sign-in on this page load,
  // so a guest that was just saved already shows its new provider.
  const token = player?.token
  useEffect(() => {
    if (!token) return
    const controller = new AbortController()
    providerLogin
      .then(() => fetchMe(token, controller.signal))
      .then((me) => {
        if (me === null) {
          savePlayer(null)
          setPlayer(null)
        } else {
          setProfile(me)
        }
      })
      .catch(() => {
        // Offline or the server is still waking up: keep the saved player.
      })
    return () => controller.abort()
  }, [token])

  // An invite link was opened: join as soon as there is a signed-in player (saved, guest or Google).
  useEffect(() => {
    if (invite && player) onRoom(player, invite)
  }, [invite, player, onRoom])

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSaving(true)
    setError(null)
    try {
      switchPlayer(await createGuest(nickname.trim()))
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : String(err))
    } finally {
      setSaving(false)
    }
  }

  async function leave(current: SignedInPlayer, isGuest: boolean) {
    if (isGuest && !window.confirm(`Bạn đang chơi với tư cách khách. Đăng xuất sẽ mất “${current.nickname}” vĩnh viễn. Tiếp tục?`)) {
      return
    }
    try {
      await signOut(current.token)
    } catch {
      // Offline: the token is still forgotten on this device.
    }
    switchPlayer(null)
    setNickname('')
    setNotice(null)
    setError(null)
  }

  async function switchToOwner(current: SignedInPlayer, owner: LinkConflict) {
    try {
      const other = await redeemLoginCode(owner.switchCode)
      signOut(current.token).catch(() => {})
      switchPlayer(other)
    } catch {
      setConflict(null)
      setError(EXPIRED)
    }
  }

  const messages = (
    <>
      {notice && <p className="up">{notice}</p>}
      {error && <p className="down">Lỗi: {error}</p>}
    </>
  )

  if (player) {
    // Until /api/me answers (or while offline) we don't know, so signing out warns as if this were a guest.
    const isGuest = profile === null || profile.providers.length === 0
    return (
      <>
      <div className="home-play">
      <section className="player form-box">
        <p>
          Xin chào, <strong>{player.nickname}</strong>!
        </p>
        {profile && (
          <p className="muted">
            {isGuest
              ? 'Bạn đang chơi với tư cách khách: tên này chỉ có trên thiết bị này.'
              : `Đăng nhập bằng ${profile.providers.map((p) => PROVIDER_NAMES[p] ?? p).join(', ')}.`}
          </p>
        )}
        {conflict && (
          <div className="conflict">
            <p>
              Tài khoản này đã thuộc về người chơi <strong>{conflict.nickname}</strong>. Nếu chuyển sang,
              khách “{player.nickname}” sẽ bị bỏ.
            </p>
            <div className="actions">
              <button type="button" onClick={() => switchToOwner(player, conflict)}>
                Chuyển sang {conflict.nickname}
              </button>
              <button type="button" className="link" onClick={() => setConflict(null)}>
                Giữ {player.nickname}
              </button>
            </div>
          </div>
        )}
        <div className="actions">
          <button type="button" onClick={() => onQuickMatch(player)}>
            Chơi nhanh
          </button>
          <button type="button" className="secondary" onClick={() => onPlay(player, 'EASY')}>
            Chơi với máy (dễ)
          </button>
          <button type="button" className="secondary" onClick={() => onPlay(player, 'HARD')}>
            Chơi với máy (khó)
          </button>
          <button type="button" className="secondary" onClick={() => onRoom(player, null)}>
            Tạo phòng
          </button>
          <button type="button" className="secondary" onClick={() => onHistory(player)}>
            Lịch sử đấu
          </button>
          {profile &&
            isGuest &&
            !conflict &&
            PROVIDERS.map((provider) => (
              <button key={provider} type="button" className="secondary" onClick={() => startSavingGuest(provider)}>
                Lưu bằng {PROVIDER_NAMES[provider]}
              </button>
            ))}
          <button type="button" className="link" onClick={() => leave(player, isGuest)}>
            Đăng xuất
          </button>
        </div>
        <form
          className="room-join"
          onSubmit={(event) => {
            event.preventDefault()
            if (roomCode.length === 5) onRoom(player, roomCode)
          }}
        >
          <label htmlFor="room-code">Vào phòng của bạn bè</label>
          <div className="row">
            <input
              id="room-code"
              value={roomCode}
              onChange={(event) => setRoomCode(event.target.value.toUpperCase())}
              placeholder="MÃ PHÒNG"
              maxLength={5}
              autoCapitalize="characters"
              autoComplete="off"
              autoCorrect="off"
              spellCheck={false}
              enterKeyHint="go"
            />
            <button type="submit" disabled={roomCode.length !== 5}>
              Vào phòng
            </button>
          </div>
        </form>
        {messages}
      </section>
      </div>
      <div className="home-side">
        <DailyCard token={player.token} onPlay={() => onDaily(player)} />
        <Leaderboard token={player.token} />
      </div>
      </>
    )
  }

  const length = nickname.trim().length
  return (
    <div className="home-play">
    <section className="player form-box">
      {invite && <p className="up">Đăng nhập hoặc nhập tên để vào phòng {invite}</p>}
      <form onSubmit={onSubmit}>
        <label htmlFor="nickname">Tên của bạn</label>
        <div className="row">
          <input
            id="nickname"
            value={nickname}
            onChange={(event) => setNickname(event.target.value)}
            placeholder="ví dụ: Huy"
            maxLength={MAX_LENGTH}
            autoComplete="nickname"
            autoCorrect="off"
            spellCheck={false}
            enterKeyHint="done"
          />
          <button type="submit" disabled={saving || length < MIN_LENGTH}>
            Vào chơi
          </button>
        </div>
      </form>
      <p className="muted">2–20 ký tự: chữ, số, dấu cách và . _ -</p>
      <p className="or">hoặc</p>
      {PROVIDERS.map((provider) => (
        <a key={provider} className="provider" href={providerSignInUrl(provider)}>
          Đăng nhập với {PROVIDER_NAMES[provider]}
        </a>
      ))}
      {messages}
    </section>
    </div>
  )
}
