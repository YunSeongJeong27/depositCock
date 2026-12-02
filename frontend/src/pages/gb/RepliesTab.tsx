import { useCallback, useEffect, useState } from 'react'
import { api, dateTime, errorMessage } from '../../api'
import { ErrorBox } from '../../components/Ui'
import { commonText } from '../../texts/common'
import { replyText as T } from '../../texts/replies'
import type { AppSettings, GroupBuy, RepliesResponse, ReplyView } from '../../types'

interface Props { groupBuy: GroupBuy; reload: () => void }

const KIND_BADGE: Record<string, string> = { ORDER: 'RESERVED', CANCEL: 'CANCELLED', PAID: 'PAID' }

/** 확인 댓글: 입금콕이 만든 초안을 판매자가 확인하고 보낸다 (2026-11-30 결정 "판매자 확인 후", 13-5-4) */
export default function RepliesTab({ groupBuy, reload }: Props) {
  const base = `/api/group-buys/${groupBuy.id}/replies`
  const [data, setData] = useState<RepliesResponse | null>(null)
  const [interval, setIntervalSeconds] = useState(10)
  const [selected, setSelected] = useState<Set<number>>(new Set())
  const [texts, setTexts] = useState<Record<number, string>>({})
  const [error, setError] = useState<string | null>(null)
  const [showDone, setShowDone] = useState(false)

  const load = useCallback(async () => {
    try {
      setData(await api.get<RepliesResponse>(base))
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [base])

  useEffect(() => {
    load()
    api.get<AppSettings>('/api/settings').then((s) => setIntervalSeconds(s.callIntervalSeconds)).catch(() => undefined)
  }, [load, groupBuy.lastSyncedAt])

  // 보내는 중이면 3초마다 다시 읽어 진행을 보여 준다
  useEffect(() => {
    if (!data || data.sending.length === 0) return
    const timer = setInterval(() => { load(); reload() }, 3000)
    return () => clearInterval(timer)
  }, [data, load, reload])

  async function run(fn: () => Promise<unknown>) {
    setError(null)
    try {
      await fn()
      setSelected(new Set())
      await load()
      reload()
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  async function saveText(r: ReplyView) {
    const body = texts[r.id]
    if (body === undefined || body === r.body) return
    await run(() => api.put(`${base}/${r.id}`, { body }))
    setTexts((t) => { const next = { ...t }; delete next[r.id]; return next })
  }

  if (!data) return <p className="muted">{error ?? '불러오는 중…'}</p>
  const pending = data.pending
  const toggle = (id: number) => setSelected((s) => { const next = new Set(s); if (next.has(id)) next.delete(id); else next.add(id); return next })

  return (
    <div>
      <p className="small muted">{T.help}</p>
      {!data.bandConnected && <div className="warn-box">{commonText.bandNotConnected}</div>}
      <ErrorBox message={error} />

      <div className="card">
        <div className="row between">
          <h3>보내기 전 ({pending.length})</h3>
          {pending.length > 0 && (
            <div className="row">
              <button className="btn small" disabled={selected.size === 0} onClick={() => run(() => api.post(`${base}/send`, { ids: [...selected] }))}>선택한 {selected.size}개 보내기</button>
              <button className="btn small primary" onClick={() => confirm(T.confirmSendAll(pending.filter((p) => p.status === 'DRAFT').length)) && run(() => api.post(`${base}/send-all`))}>모두 보내기</button>
              <button className="btn small" onClick={() => confirm(T.confirmSkipAll(pending.length)) && run(() => api.post(`${base}/skip-all`))}>모두 건너뛰기</button>
            </div>
          )}
        </div>
        {pending.length === 0 && <p className="muted small">{T.empty}</p>}
        {pending.map((r) => (
          <div key={r.id} className="reply-item">
            <div className="row between">
              <label className="check" style={{ margin: 0 }}>
                <input type="checkbox" checked={selected.has(r.id)} onChange={() => toggle(r.id)} />
                <span className={`badge badge-${KIND_BADGE[r.kind]}`}>{r.kindLabel}</span>
                <b>{r.customerName}</b>{r.orderNo != null && <span className="muted small">{r.orderNo}번 주문</span>}
              </label>
              <span className="muted small">{dateTime(r.createdAt)}</span>
            </div>
            {r.status === 'FAILED' && <div className="error-box small">보내지 못함: {r.error}</div>}
            <textarea className="reply-text" value={texts[r.id] ?? r.body} maxLength={2000}
              onChange={(e) => setTexts({ ...texts, [r.id]: e.target.value })} onBlur={() => saveText(r)} />
            <div className="row">
              <button className="btn small primary" onClick={async () => { await saveText(r); run(() => api.post(`${base}/send`, { ids: [r.id] })) }}>보내기</button>
              <button className="btn small" onClick={() => run(() => api.post(`${base}/${r.id}/skip`))}>건너뛰기</button>
              {r.edited && <span className="small muted">직접 고친 문구</span>}
            </div>
          </div>
        ))}
      </div>

      {data.sending.length > 0 && (
        <div className="card">
          <div className="row between">
            <h3>보내는 중 ({data.sending.length})</h3>
            <button className="btn small" onClick={() => run(() => api.post(`${base}/cancel-queued`))}>보내기 멈춤</button>
          </div>
          <p className="small muted">{T.sendingHelp(interval)}</p>
          {data.sending.map((r) => <div key={r.id} className="small" style={{ padding: '4px 0' }}>⏳ {r.customerName} · {r.body}</div>)}
        </div>
      )}

      {data.done.length > 0 && (
        <div className="card">
          <div className="row between">
            <h3>보낸 것·건너뛴 것 ({data.done.length})</h3>
            <button className="btn small" onClick={() => setShowDone(!showDone)}>{showDone ? '접기' : '보기'}</button>
          </div>
          {showDone && (
            <>
              <p className="small muted">{T.doneHelp}</p>
              {data.done.map((r) => (
                <div key={r.id} className="reply-item">
                  <div className="row between">
                    <span><span className={`badge badge-${r.status === 'SENT' ? 'PAID' : 'DRAFT'}`}>{r.statusLabel}</span> <b>{r.customerName}</b> <span className="muted small">{r.kindLabel} · {dateTime(r.sentAt ?? r.createdAt)}</span></span>
                    {r.status === 'SENT' && !r.removedAt && (
                      r.canRemove
                        ? <button className="btn small danger" onClick={() => confirm(T.confirmRemove) && run(() => api.post(`${base}/${r.id}/remove-from-band`))}>밴드에서 지우기</button>
                        : <span className="small muted">{T.notFoundYet}</span>
                    )}
                    {r.removedAt && <span className="small muted">밴드에서 지움 {dateTime(r.removedAt)}</span>}
                  </div>
                  <div className="small pre">{r.body}</div>
                </div>
              ))}
            </>
          )}
        </div>
      )}
    </div>
  )
}
