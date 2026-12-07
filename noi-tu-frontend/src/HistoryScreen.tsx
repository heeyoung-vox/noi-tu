import { useCallback, useEffect, useRef, useState } from 'react'
import { fetchHistory, type HistoryItem } from './api'

const MODE_LABEL: Record<HistoryItem['mode'], string> = {
  SOLO: 'Chơi với máy',
  ROOM: 'Phòng',
  QUICK: 'Chơi nhanh',
  DAILY: 'Thử thách hôm nay',
}

const dateFormat = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })

function ratingText(change: number): string {
  return change > 0 ? `+${change}` : change < 0 ? `−${Math.abs(change)}` : '0'
}

/** Paged list of the player's finished games. */
export function HistoryScreen({ token, onExit }: { token: string; onExit: () => void }) {
  const [items, setItems] = useState<HistoryItem[]>([])
  const [hasMore, setHasMore] = useState(false)
  const [loading, setLoading] = useState(true)
  const [failed, setFailed] = useState(false)
  const nextPage = useRef(0)

  const request = useCallback(() => {
    return fetchHistory(token, nextPage.current)
      .then((page) => {
        nextPage.current += 1
        setItems((previous) => [...previous, ...page.items])
        setHasMore(page.hasMore)
        setFailed(false)
      })
      .catch(() => setFailed(true))
      .finally(() => setLoading(false))
  }, [token])

  // The first page: `loading` already starts true, so nothing is set synchronously here.
  useEffect(() => {
    void request()
  }, [request])

  function load() {
    setLoading(true)
    void request()
  }

  return (
    <section className="hist-screen">
      <header className="game-header">
        <button type="button" className="link" onClick={onExit}>
          ← Quay lại
        </button>
        <span className="muted">Lịch sử đấu</span>
      </header>
      {items.length === 0 && !loading && !failed && <p className="muted">Bạn chưa chơi ván nào.</p>}
      <ul className="hist-list">
        {items.map((item) => (
          <li key={item.id} className="hist-row">
            <div className="hist-top">
              <span className="hist-mode">{MODE_LABEL[item.mode] ?? item.mode}</span>
              <span className={`hist-badge ${item.result === 'WON' ? 'hist-won' : 'hist-lost'}`}>
                {item.result === 'WON' ? 'Thắng' : 'Thua'}
              </span>
              {item.ratingChange !== null && (
                <span className={item.ratingChange >= 0 ? 'hist-up' : 'hist-down'}>{ratingText(item.ratingChange)}</span>
              )}
            </div>
            <div className="muted hist-meta">
              {item.words} từ
              {item.opponents.length > 0 && ` · ${item.opponents.join(', ')}`} · {dateFormat.format(new Date(item.endedAt))}
            </div>
          </li>
        ))}
      </ul>
      {loading && <p className="muted">Đang tải…</p>}
      {failed && (
        <p className="down">
          Không tải được lịch sử.{' '}
          <button type="button" className="link" onClick={load}>
            Thử lại
          </button>
        </p>
      )}
      {hasMore && !loading && (
        <button type="button" className="secondary" onClick={load}>
          Xem thêm
        </button>
      )}
    </section>
  )
}
