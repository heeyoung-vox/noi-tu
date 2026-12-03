import { useEffect, useState, type FormEvent } from 'react'
import { createGuest, fetchMe, providerSignInUrl, redeemLoginCode, type SignedInPlayer } from './api'

const STORAGE_KEY = 'noitu.player'
const MIN_LENGTH = 2
const MAX_LENGTH = 20

function loadPlayer(): SignedInPlayer | null {
  try {
    const saved = localStorage.getItem(STORAGE_KEY)
    return saved ? (JSON.parse(saved) as SignedInPlayer) : null
  } catch {
    return null
  }
}

type ProviderLogin = { player: SignedInPlayer } | { error: string } | null

/**
 * After signing in with Google, the backend sends the browser to `/#login=<one-time code>` (or `/#login-error`).
 * This runs once when the page loads, outside React, so React's development double-render can't spend the code twice.
 */
async function finishProviderLogin(): Promise<ProviderLogin> {
  const hash = window.location.hash
  if (!hash.startsWith('#login')) return null
  history.replaceState(null, '', window.location.pathname + window.location.search)
  const code = new URLSearchParams(hash.slice(1)).get('login')
  if (!code) return { error: 'Đăng nhập Google không thành công. Hãy thử lại.' }
  try {
    return { player: await redeemLoginCode(code) }
  } catch {
    return { error: 'Phiên đăng nhập đã hết hạn. Hãy thử lại.' }
  }
}

const providerLogin = finishProviderLogin()

function savePlayer(player: SignedInPlayer | null) {
  try {
    if (player) localStorage.setItem(STORAGE_KEY, JSON.stringify(player))
    else localStorage.removeItem(STORAGE_KEY)
  } catch {
    // Private mode or blocked storage: the player just won't survive a reload.
  }
}

export function PlayerBox() {
  const [player, setPlayer] = useState<SignedInPlayer | null>(loadPlayer)
  const [nickname, setNickname] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    let active = true
    providerLogin.then((result) => {
      if (!active || !result) return
      if ('player' in result) {
        savePlayer(result.player)
        setPlayer(result.player)
      } else {
        setError(result.error)
      }
    })
    return () => {
      active = false
    }
  }, [])

  // A saved token can stop working (revoked, or the player was deleted). Check it once per token.
  const token = player?.token
  useEffect(() => {
    if (!token) return
    const controller = new AbortController()
    fetchMe(token, controller.signal)
      .then((me) => {
        if (me === null) {
          savePlayer(null)
          setPlayer(null)
        }
      })
      .catch(() => {
        // Offline or the server is still waking up: keep the saved player.
      })
    return () => controller.abort()
  }, [token])

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSaving(true)
    setError(null)
    try {
      const created = await createGuest(nickname.trim())
      savePlayer(created)
      setPlayer(created)
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : String(err))
    } finally {
      setSaving(false)
    }
  }

  function forget() {
    savePlayer(null)
    setPlayer(null)
    setNickname('')
  }

  if (player) {
    return (
      <section className="player">
        <p>
          Xin chào, <strong>{player.nickname}</strong>!{' '}
          <button type="button" className="link" onClick={forget}>
            Đổi tên
          </button>
        </p>
      </section>
    )
  }

  const length = nickname.trim().length
  return (
    <section className="player form-box">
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
      <a className="provider" href={providerSignInUrl('google')}>
        Đăng nhập với Google
      </a>
      {error && <p className="down">Lỗi: {error}</p>}
    </section>
  )
}
