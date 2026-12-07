const KEY = 'noitu.invite'
const PATTERN = /^#room=([A-Z0-9]{5})$/

/**
 * Invite links look like `/#room=ABCDE`. The code is kept in sessionStorage (so it survives a Google sign-in
 * redirect in this tab) and removed from the address bar.
 */
export function captureInvite() {
  const match = PATTERN.exec(window.location.hash)
  if (!match) return
  history.replaceState(null, '', window.location.pathname + window.location.search)
  try {
    sessionStorage.setItem(KEY, match[1])
  } catch {
    // Without storage the invite only works if the player is already signed in.
  }
}

export function getInvite(): string | null {
  try {
    return sessionStorage.getItem(KEY)
  } catch {
    return null
  }
}

export function clearInvite() {
  try {
    sessionStorage.removeItem(KEY)
  } catch {
    // Nothing to clear.
  }
}

captureInvite()
