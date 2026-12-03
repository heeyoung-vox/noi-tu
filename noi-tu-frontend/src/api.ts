export const API_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080'

export type WordCheckResult = {
  valid: boolean
  word: string | null
  lastSyllable: string | null
  nextWordCount: number
  nextWordExamples: string[]
}

export async function checkWord(text: string): Promise<WordCheckResult> {
  const response = await fetch(`${API_URL}/api/words/check?${new URLSearchParams({ text })}`)
  if (!response.ok) {
    const problem: { detail?: string } | null = await response.json().catch(() => null)
    throw new Error(problem?.detail ?? `HTTP ${response.status}`)
  }
  return response.json()
}
