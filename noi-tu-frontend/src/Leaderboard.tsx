import { useEffect, useState } from 'react'
import { fetchMyRating, fetchRatingLeaderboard, type MyRating, type RatingRow } from './api'

/** Rating top 20 plus my own rating. */
export function Leaderboard({ token }: { token: string }) {
  const [rows, setRows] = useState<RatingRow[] | null>(null)
  const [mine, setMine] = useState<MyRating | null>(null)
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    let active = true
    fetchRatingLeaderboard(token)
      .then((list) => active && setRows(list))
      .catch(() => active && setFailed(true))
    fetchMyRating(token)
      .then((rating) => active && setMine(rating))
      .catch(() => {})
    return () => {
      active = false
    }
  }, [token])

  return (
    <section className="form-box board-card">
      <h2 className="board-title">Bảng xếp hạng</h2>
      {mine && (
        <p>
          Điểm của bạn: <strong>{mine.rating}</strong> <span className="muted">({mine.games} trận)</span>
        </p>
      )}
      {failed && <p className="muted">Chưa tải được bảng xếp hạng.</p>}
      {!rows && !failed && <p className="muted">Đang tải…</p>}
      {rows && rows.length === 0 && <p className="muted">Chưa có ai trên bảng.</p>}
      {rows && rows.length > 0 && (
        <ol className="board-list">
          {rows.map((row) => (
            <li key={row.rank}>
              <span className="board-rank">{row.rank}</span>
              <span className="board-name">{row.nickname}</span>
              <span>{row.rating}</span>
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}
