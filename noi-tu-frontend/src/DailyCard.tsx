import { useEffect, useState } from 'react'
import { fetchDaily, type DailyInfo } from './api'
import { WordTiles } from './WordTiles'

/** Today's challenge: start word, my best, a play button and the top 10. */
export function DailyCard({ token, onPlay }: { token: string; onPlay: () => void }) {
  const [daily, setDaily] = useState<DailyInfo | null>(null)
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    let active = true
    fetchDaily(token)
      .then((info) => active && setDaily(info))
      .catch(() => active && setFailed(true))
    return () => {
      active = false
    }
  }, [token])

  return (
    <section className="form-box daily-card">
      <h2 className="daily-title">Thử thách hôm nay</h2>
      {failed && <p className="muted">Chưa tải được thử thách.</p>}
      {!daily && !failed && <p className="muted">Đang tải…</p>}
      {daily && (
        <>
          <p>
            Từ bắt đầu: <WordTiles word={daily.startWord} small />
          </p>
          <p className="muted">
            Kỷ lục của bạn: {daily.bestLength === null ? 'Chưa chơi' : `${daily.bestLength} từ`}
          </p>
          <button type="button" onClick={onPlay}>
            Chơi
          </button>
          {daily.leaderboard.length > 0 && (
            <ol className="daily-list">
              {daily.leaderboard.slice(0, 10).map((row) => (
                <li key={row.rank}>
                  <span className="daily-rank">{row.rank}</span>
                  <span className="daily-name">{row.nickname}</span>
                  <span>{row.length} từ</span>
                </li>
              ))}
            </ol>
          )}
        </>
      )}
    </section>
  )
}
