import { useState, type FormEvent } from 'react'
import { checkWord, type WordCheckResult } from './api'

const MAX_LENGTH = 60

type Check =
  | { state: 'idle' }
  | { state: 'loading' }
  | { state: 'done'; typed: string; result: WordCheckResult }
  | { state: 'error'; message: string }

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
    } catch (error: unknown) {
      setCheck({ state: 'error', message: error instanceof Error ? error.message : String(error) })
    }
  }

  return (
    <section className="word-check">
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
        {check.state === 'error' && <p className="down">Lỗi: {check.message}</p>}
        {check.state === 'done' && <ResultText typed={check.typed} result={check.result} />}
      </div>
    </section>
  )
}

function ResultText({ typed, result }: { typed: string; result: WordCheckResult }) {
  if (!result.valid) {
    return <p className="down">✗ “{typed}” không có trong từ điển.</p>
  }
  return (
    <>
      <p className="up">✓ “{result.word}” có trong từ điển.</p>
      {result.nextWordCount === 0 ? (
        <p>Ngõ cụt: không có từ nào bắt đầu bằng “{result.lastSyllable}”.</p>
      ) : (
        <p>
          Có {result.nextWordCount} từ bắt đầu bằng “{result.lastSyllable}”, ví dụ:{' '}
          {result.nextWordExamples.join(', ')}
          {result.nextWordCount > result.nextWordExamples.length && ', …'}
        </p>
      )}
    </>
  )
}
