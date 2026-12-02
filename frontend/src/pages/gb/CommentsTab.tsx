import { useCallback, useEffect, useMemo, useState } from 'react'
import { api, errorMessage, itemsText, shortTime } from '../../api'
import { ErrorBox } from '../../components/Ui'
import { commentText as T } from '../../texts/comments'
import type { CommentsResponse, CommentView, GroupBuy, ProductOption } from '../../types'

interface Props { groupBuy: GroupBuy; reload: () => void }

type Filter = 'all' | 'review' | 'order' | 'other' | 'excluded'
const FILTERS: { key: Filter; label: string }[] = [
  { key: 'all', label: '전체' },
  { key: 'review', label: '확인 필요' },
  { key: 'order', label: '주문·취소' },
  { key: 'other', label: '주문 아님' },
  { key: 'excluded', label: '집계 제외' },
]

function matches(c: CommentView, f: Filter) {
  switch (f) {
    case 'all': return true
    case 'review': return !c.excludedLabel && c.type === 'REVIEW'
    case 'order': return !c.excludedLabel && (c.type === 'ORDER' || c.type === 'CANCEL')
    case 'other': return !c.excludedLabel && c.type === 'NOT_ORDER'
    case 'excluded': return c.excludedLabel !== null
  }
}

const TYPE_BADGE: Record<string, string> = { ORDER: 'PAID', CANCEL: 'CANCELLED', REVIEW: 'CHECK', NOT_ORDER: 'DRAFT' }

/** 댓글: 가져온 댓글과 해석 결과. 확인 필요 댓글은 판매자가 상품·수량을 정한다 (13-5-2) */
export default function CommentsTab({ groupBuy, reload }: Props) {
  const [data, setData] = useState<CommentsResponse | null>(null)
  const [filter, setFilter] = useState<Filter>('all')
  const [editing, setEditing] = useState<number | null>(null)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    try {
      const res = await api.get<CommentsResponse>(`/api/group-buys/${groupBuy.id}/comments`)
      setData(res)
      if (res.reviewCount > 0) setFilter((f) => (f === 'all' ? 'review' : f))
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [groupBuy.id])

  useEffect(() => { load() }, [load, groupBuy.lastSyncedAt])

  const shown = useMemo(() => (data?.comments ?? []).filter((c) => matches(c, filter)).slice().reverse(), [data, filter])

  async function save(c: CommentView, body: unknown) {
    setError(null)
    try {
      await api.put(`/api/group-buys/${groupBuy.id}/comments/${c.id}/resolution`, body)
      setEditing(null)
      await load()
      reload()
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  async function clear(c: CommentView) {
    try {
      await api.del(`/api/group-buys/${groupBuy.id}/comments/${c.id}/resolution`)
      await load()
      reload()
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  if (!data) return <p className="muted">{error ?? '불러오는 중…'}</p>
  if (data.purged) return <p className="muted">{T.purged}</p>

  return (
    <div>
      <p className="small muted">{T.help}</p>
      <div className="row mb">
        {FILTERS.map((f) => (
          <button key={f.key} className={`btn small${filter === f.key ? ' primary' : ''}`} onClick={() => setFilter(f.key)}>
            {f.label} ({data.comments.filter((c) => matches(c, f.key)).length})
          </button>
        ))}
      </div>
      <ErrorBox message={error} />
      {data.comments.length === 0 && <p className="muted">{T.empty}</p>}
      {shown.map((c) => (
        <div key={c.id} className={`card comment-card${c.excludedLabel ? ' dim-card' : ''}`}>
          <div className="row between">
            <div>
              <b>{c.authorName}</b> <span className="muted small">{shortTime(c.commentedAt)}</span>
              {c.orderNo != null && <span className="chip">{c.orderNo}번 주문</span>}
            </div>
            <div className="row" style={{ gap: 4 }}>
              {c.excludedLabel
                ? <span className="badge badge-DRAFT">{c.excludedLabel}</span>
                : <span className={`badge badge-${TYPE_BADGE[c.type]}`}>{c.typeLabel}</span>}
              {c.manual && <span className="badge badge-RESERVED">{T.resolvedNote}</span>}
            </div>
          </div>
          <div className="comment-content">{c.content || <span className="muted">(글자 없음: 사진·스티커)</span>}</div>
          {!c.excludedLabel && (
            <div className="small mt">
              {c.type === 'ORDER' && <>→ {itemsText(c.items)}</>}
              {c.type === 'CANCEL' && <>→ 취소: {c.cancelAll ? '이 구매자 주문 전체' : c.cancelProducts.join(', ')}</>}
              {c.type === 'REVIEW' && <span style={{ color: 'var(--danger)' }}>→ {c.reviewReason}{c.items.length > 0 && ` (추정: ${itemsText(c.items)})`}</span>}
              {c.memo && c.type !== 'NOT_ORDER' && <span className="muted"> · 메모: {c.memo}</span>}
            </div>
          )}
          {!c.excludedLabel && (
            <div className="row mt">
              <button className="btn small" onClick={() => setEditing(editing === c.id ? null : c.id)}>{c.type === 'REVIEW' ? '상품·수량 정하기' : '직접 정하기'}</button>
              {c.manual && <button className="btn small" onClick={() => clear(c)}>자동으로 되돌리기</button>}
            </div>
          )}
          {editing === c.id && <ResolveForm comment={c} products={data.products} onSave={(body) => save(c, body)} />}
        </div>
      ))}
    </div>
  )
}

function ResolveForm({ comment, products, onSave }: { comment: CommentView; products: ProductOption[]; onSave: (body: unknown) => void }) {
  const [quantities, setQuantities] = useState<Record<number, string>>(() =>
    Object.fromEntries(comment.items.map((i) => [i.productId, String(i.quantity)])))
  return (
    <div className="edit-box mt">
      <p className="small muted">{T.resolveHelp} {T.editedNote}</p>
      <div className="edit-items">
        {products.map((p) => (
          <label key={p.id} className="edit-item">
            <span className="grow">{p.no}번 {p.displayName}</span>
            <input type="number" min={0} max={9999} value={quantities[p.id] ?? ''} onChange={(e) => setQuantities({ ...quantities, [p.id]: e.target.value })} />
          </label>
        ))}
      </div>
      <div className="row mt">
        <button className="btn small primary" onClick={() => onSave({
          notOrder: false,
          items: products.map((p) => ({ productId: p.id, quantity: Number(quantities[p.id] || 0) })).filter((i) => i.quantity > 0),
        })}>이렇게 정하기</button>
        <button className="btn small" onClick={() => onSave({ notOrder: true, items: [] })}>주문 아님</button>
      </div>
    </div>
  )
}
