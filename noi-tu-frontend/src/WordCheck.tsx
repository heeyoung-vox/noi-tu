import { useState, type FormEvent } from 'react'
import { checkWord, reportWord, type SignedInPlayer, type WordCheckResult } from './api'

const MAX_LENGTH = 60

type Check =
  | { state: 'idle' }
  | { state: 'loading' }
  | { state: 'done'; typed: string; result: WordCheckResult }
  | { state: 'error'; message: string }

function savedToken(): string | null {
  try {
    return (JSON.parse(localStorage.getItem('noitu.player') ?? 'null') as SignedInPlayer | null)?.token ?? null
  } catch {
    return null
  }
}

export function WordCheck() {
  const [text, setText] = useState('')
  const [check, setCheck] = useState<Check>({ state: 'idle' })

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const typed = text.trim()
    if (!typed) return
    setCheck({ state: 'loading' })
    try {
      setCheck({ state: 'done', typed, result: await checkWord(typed) })
    } catch {
      // The server's own message is English ("Validation failure"), so show a Vietnamese one instead.
      setCheck({ state: 'error', message: `Không kiểm tra được từ này (tối đa ${MAX_LENGTH} ký tự). Hãy thử lại.` })
    }
  }

  return (
    <section className="form-box word-check">
      <form onSubmit={onSubmit}>
        <label htmlFor="word">Kiểm tra một từ</label>
        <div className="row">
          <input
            id="word"
            value={text}
            onChange={(event) => setText(event.target.value)}
            placeholder="ví dụ: hòa bình"
            maxLength={MAX_LENGTH}
            autoComplete="off"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
            enterKeyHint="go"
          />
          <button type="submit" disabled={check.state === 'loading' || !text.trim()}>
            Kiểm tra
          </button>
        </div>
      </form>

      <div className="result" aria-live="polite">
        {check.state === 'loading' && <p className="muted">Đang kiểm tra…</p>}
        {check.state === 'error' && <p className="down">{check.message}</p>}
        {check.state === 'done' && <ResultText typed={check.typed} result={check.result} token={savedToken()} />}
      </div>
    </section>
  )
}

function ReportButton({ typed, token }: { typed: string; token: string }) {
  const [state, setState] = useState<'idle' | 'sending' | 'sent' | 'limit' | 'error'>('idle')
  async function send() {
    setState('sending')
    try {
      setState((await reportWord(token, typed)) === 'limit' ? 'limit' : 'sent')
    } catch {
      setState('error')
    }
  }
  if (state === 'sent') return <p className="up">Đã gửi, cảm ơn!</p>
  if (state === 'limit') return <p className="down">Bạn đã báo quá nhiều từ hôm nay</p>
  return (
    <>
      <button type="button" className="link" disabled={state === 'sending'} onClick={() => void send()}>
        Báo từ này còn thiếu
      </button>
      {state === 'error' && <p className="down">Không gửi được, hãy thử lại.</p>}
    </>
  )
}

function ResultText({ typed, result, token }: { typed: string; result: WordCheckResult; token: string | null }) {
  if (!result.valid) {
    return (
      <>
        <p className="down">✗ “{typed}” không có trong từ điển.</p>
        {token && <ReportButton key={typed} typed={typed} token={token} />}
      </>
    )
  }
  return (
    <>
      <p className="up">✓ “{result.word}” có trong từ điển.</p>
      {result.nextWordCount === 0 ? (
        <p>Ngõ cụt: không có từ nào bắt đầu bằng “{result.lastSyllable}”.</p>
      ) : (
        <p>
          Có {result.nextWordCount} từ bắt đầu bằng “{result.lastSyllable}”.
        </p>
      )}
    </>
  )
}
