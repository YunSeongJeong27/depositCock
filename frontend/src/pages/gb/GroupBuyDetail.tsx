import { useCallback, useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { ago, api, download, errorMessage, storageGet, storageSet, won } from '../../api'
import { CopyButton, ErrorBox, Stat, StatusBadge } from '../../components/Ui'
import { groupBuyText as T } from '../../texts/groupBuy'
import type { GroupBuyDetailResponse, SyncResult } from '../../types'
import CommentsTab from './CommentsTab'
import DepositTab from './DepositTab'
import OrdersTab from './OrdersTab'
import PickupTab from './PickupTab'
import RepliesTab from './RepliesTab'

type Tab = 'orders' | 'comments' | 'replies' | 'deposit' | 'pickup'
const TABS: { key: Tab; label: string }[] = [
  { key: 'orders', label: '주문' },
  { key: 'comments', label: '댓글' },
  { key: 'replies', label: '확인 댓글' },
  { key: 'deposit', label: '입금 대조' },
  { key: 'pickup', label: '수령 체크' },
]

/** 공구 상세: 요약 + 탭 (주문·댓글·확인 댓글·입금 대조·수령 체크) */
export default function GroupBuyDetail() {
  const { id } = useParams()
  const navigate = useNavigate()
  const location = useLocation()
  const [data, setData] = useState<GroupBuyDetailResponse | null>(null)
  const [tab, setTab] = useState<Tab>(() => (storageGet('gb.tab') as Tab) || 'orders')
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>((location.state as { notice?: string } | null)?.notice ?? null)
  const [syncing, setSyncing] = useState(false)
  const [showGuide, setShowGuide] = useState(false)

  const load = useCallback(async () => {
    try {
      setData(await api.get<GroupBuyDetailResponse>(`/api/group-buys/${id}/detail`))
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [id])

  useEffect(() => {
    load()
    // 자동 가져오기 결과가 보이게 20초마다 다시 읽는다 (창이 보일 때만)
    const timer = setInterval(() => { if (document.visibilityState === 'visible') load() }, 20_000)
    return () => clearInterval(timer)
  }, [load])

  function choose(t: Tab) {
    setTab(t)
    storageSet('gb.tab', t)
  }

  async function syncNow() {
    setSyncing(true)
    setError(null)
    setNotice(T.syncing)
    try {
      const r = await api.post<SyncResult>(`/api/group-buys/${id}/sync`)
      setNotice(T.syncDone(r))
    } catch (e) {
      setNotice(null)
      setError(errorMessage(e))
    } finally {
      setSyncing(false)
      load()
    }
  }

  async function action(path: string, confirmText?: string) {
    if (confirmText && !confirm(confirmText)) return
    setError(null)
    try {
      await api.post(`/api/group-buys/${id}/${path}`)
      load()
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  async function remove() {
    if (!data || !confirm(T.confirmDelete(data.groupBuy.title))) return
    try {
      await api.del(`/api/group-buys/${id}`)
      navigate('/')
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  async function purge() {
    if (!confirm(T.confirmPurge)) return
    try {
      await api.del(`/api/group-buys/${id}/comments`)
      load()
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  if (!data) return <div className="page-loading">{error ?? '불러오는 중…'}</div>
  const g = data.groupBuy
  const d = data.dashboard
  const badge = (t: Tab) => t === 'comments' ? d.reviewCount : t === 'replies' ? d.pendingReplyCount : 0

  return (
    <div>
      <div className="row between">
        <div>
          <h1 style={{ marginBottom: 0 }}>{g.title} <StatusBadge status={g.status} label={g.statusLabel} /></h1>
          <div className="muted small">
            {g.bandName} · 마지막 가져오기 {ago(g.lastSyncedAt)}
            {g.closeAt && ` · 마감 ${g.closeAt.replace('T', ' ').slice(0, 16)}`}
          </div>
        </div>
        <div className="row">
          {g.status === 'OPEN' && !g.commentsPurgedAt && (
            <button className="btn primary" disabled={syncing} onClick={syncNow}>{syncing ? '가져오는 중…' : '지금 가져오기'}</button>
          )}
          <Link className="btn" to={`/group-buys/${g.id}/edit`}>공구 수정</Link>
          <button className="btn" onClick={() => download(`/api/group-buys/${g.id}/export.xlsx`, '주문정리표.xlsx').catch((e) => setError(errorMessage(e)))}>엑셀</button>
          {g.status === 'OPEN'
            ? <button className="btn" onClick={() => action('close', T.confirmClose)}>마감</button>
            : !g.commentsPurgedAt && <button className="btn" onClick={() => action('open')}>다시 열기</button>}
        </div>
      </div>

      {g.syncError && <div className="error-box">⚠ 댓글 가져오기 실패: {g.syncError}</div>}
      {notice && <div className="success-box">{notice}</div>}
      <ErrorBox message={error} />
      {g.keywordNotices.map((n) => <div key={n} className="warn-box small">{n}</div>)}
      {d.reviewCount > 0 && <div className="warn-box">{T.reviewBanner(d.reviewCount)} <button className="link-button" onClick={() => choose('comments')}>댓글 보기</button></div>}
      {d.mismatchCount > 0 && <div className="warn-box">{T.mismatchBanner(d.mismatchCount)}</div>}
      {d.pendingReplyCount > 0 && tab !== 'replies' && <div className="banner info" style={{ borderRadius: 8, marginBottom: 10 }}>{T.replyBanner(d.pendingReplyCount)} <button className="link-button" onClick={() => choose('replies')}>확인 댓글 보기</button></div>}

      <div className="stats mt">
        <Stat label="주문" value={`${d.orderCount}건`} />
        <Stat label="수량" value={`${d.totalQuantity}개`} />
        <Stat label="금액" value={won(d.totalAmount)} />
        <Stat label="입금 확인" value={d.paidCount} tone="ok" />
        <Stat label="미입금" value={d.unpaidCount} tone={d.unpaidCount ? 'warn' : undefined} />
        <Stat label="수령" value={d.pickedUpCount} />
        {d.refundPendingCount > 0 && <Stat label="환불 필요" value={d.refundPendingCount} tone="danger" />}
        <Stat label="취소" value={d.cancelledCount} />
      </div>

      <div className="card">
        <div className="row between">
          <b>{T.guideTitle}</b>
          <div className="row"><CopyButton text={g.guideText} /><button className="btn small" onClick={() => setShowGuide(!showGuide)}>{showGuide ? '접기' : '보기'}</button></div>
        </div>
        {showGuide && <><p className="small muted">{T.guideHelp}</p><pre className="guide-box">{g.guideText}</pre></>}
      </div>

      <div className="tabs">
        {TABS.map((t) => (
          <button key={t.key} className={tab === t.key ? 'active' : ''} onClick={() => choose(t.key)}>
            {t.label}{badge(t.key) > 0 && <span className="tab-count">{badge(t.key)}</span>}
          </button>
        ))}
      </div>

      {tab === 'orders' && <OrdersTab groupBuy={g} orders={data.orders} reload={load} />}
      {tab === 'comments' && <CommentsTab groupBuy={g} reload={load} />}
      {tab === 'replies' && <RepliesTab groupBuy={g} reload={load} />}
      {tab === 'deposit' && <DepositTab groupBuy={g} reload={load} />}
      {tab === 'pickup' && <PickupTab groupBuy={g} orders={data.orders} reload={load} />}

      <div className="card mt">
        <h3>공구 정리</h3>
        {g.status === 'CLOSED' && !g.commentsPurgedAt && (
          <div className="row between mb">
            <span className="small muted">{T.purgeHelp}</span>
            <button className="btn small" onClick={purge}>댓글 원문 지우기</button>
          </div>
        )}
        <div className="row between">
          <span className="small muted">공구를 지우면 이 공구의 댓글·주문·입금 기록이 모두 지워집니다.</span>
          <button className="btn small danger" onClick={remove}>공구 삭제</button>
        </div>
      </div>
    </div>
  )
}
