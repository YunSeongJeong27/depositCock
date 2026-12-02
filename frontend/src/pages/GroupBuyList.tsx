import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ago, api, errorMessage, won } from '../api'
import { ErrorBox, StatusBadge } from '../components/Ui'
import { groupBuyText as T } from '../texts/groupBuy'
import type { GroupBuySummary } from '../types'

/** 공구 목록: 공구마다 주문·입금·확인 필요·보낼 확인 댓글 수 */
export default function GroupBuyList() {
  const [list, setList] = useState<GroupBuySummary[] | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    const load = () => api.get<GroupBuySummary[]>('/api/group-buys').then(setList).catch((e) => setError(errorMessage(e)))
    load()
    // 자동 가져오기 결과가 보이게 30초마다 다시 읽는다
    const timer = setInterval(load, 30_000)
    return () => clearInterval(timer)
  }, [])

  return (
    <div>
      <div className="row between mb">
        <h1>공구</h1>
        <Link to="/group-buys/new" className="btn primary">새 공구 등록</Link>
      </div>
      <ErrorBox message={error} />
      {list && list.length === 0 && <div className="card muted">{T.emptyList}</div>}
      <div className="card-grid">
        {list?.map((g) => {
          const d = g.dashboard
          return (
            <Link key={g.id} to={`/group-buys/${g.id}`} className="list-item">
              <div className="card">
                <div className="row between">
                  <b>{g.title}</b>
                  <StatusBadge status={g.status} label={g.statusLabel} />
                </div>
                <div className="muted small">{g.bandName ?? ''} · 댓글 {d.commentCount}개 · 마지막 가져오기 {ago(g.lastSyncedAt)}</div>
                {g.syncError && <div className="small" style={{ color: 'var(--danger)' }}>⚠ {g.syncError}</div>}
                <div className="row small mt" style={{ gap: 6 }}>
                  <span className="chip">주문 {d.orderCount}건 · {won(d.totalAmount)}</span>
                  <span className="chip">입금 확인 {d.paidCount} / 미입금 {d.unpaidCount}</span>
                  <span className="chip">수령 {d.pickedUpCount}</span>
                  {d.reviewCount > 0 && <span className="badge badge-CHECK">확인 필요 댓글 {d.reviewCount}</span>}
                  {d.mismatchCount > 0 && <span className="badge badge-SUGGESTED">댓글과 다름 {d.mismatchCount}</span>}
                  {d.pendingReplyCount > 0 && <span className="badge badge-AWAITING_DEPOSIT">보낼 확인 댓글 {d.pendingReplyCount}</span>}
                  {d.refundPendingCount > 0 && <span className="badge badge-CANCELLED">환불 필요 {d.refundPendingCount}</span>}
                </div>
              </div>
            </Link>
          )
        })}
      </div>
    </div>
  )
}
