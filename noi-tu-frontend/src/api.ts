export const API_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080'

export type WordCheckResult = {
  valid: boolean
  word: string | null
  lastSyllable: string | null
  nextWordCount: number
}

export type SignedInPlayer = {
  id: string
  nickname: string
  token: string
}

export async function checkWord(text: string): Promise<WordCheckResult> {
  return readJson(await fetch(`${API_URL}/api/words/check?${new URLSearchParams({ text })}`))
}

export async function createGuest(nickname: string): Promise<SignedInPlayer> {
  return readJson(
    await fetch(`${API_URL}/api/players`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ nickname }),
    }),
  )
}

/** Where the browser goes to sign in with a provider. The backend sends it back to `/#login=<code>`. */
export function providerSignInUrl(provider: 'google'): string {
  return `${API_URL}/oauth2/authorization/${provider}`
}

/** Swaps the one-time code from `#login=` for a token. */
export async function redeemLoginCode(code: string): Promise<SignedInPlayer> {
  return readJson(
    await fetch(`${API_URL}/api/sessions`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ code }),
    }),
  )
}

export type CurrentPlayer = {
  id: string
  nickname: string
}

/** The player this token belongs to, or null if the server no longer accepts it (401). */
export async function fetchMe(token: string, signal?: AbortSignal): Promise<CurrentPlayer | null> {
  const response = await fetch(`${API_URL}/api/me`, {
    headers: { Authorization: `Bearer ${token}` },
    signal,
  })
  if (response.status === 401) return null
  return readJson(response)
}

/** The JSON body, or an Error carrying the server's ProblemDetail message. */
async function readJson<T>(response: Response): Promise<T> {
  if (!response.ok) {
    const problem: { detail?: string } | null = await response.json().catch(() => null)
    throw new Error(problem?.detail ?? `HTTP ${response.status}`)
  }
  return response.json()
}
