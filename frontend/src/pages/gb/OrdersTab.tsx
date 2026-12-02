import { Fragment, useMemo, useState } from 'react'
import { api, dateTime, errorMessage, itemsText, shortTime, won } from '../../api'
import { ErrorBox, StatusBadge } from '../../components/Ui'
import { orderText as T } from '../../texts/orders'
import type { GroupBuy, SellerOrder } from '../../types'

interface Props { groupBuy: GroupBuy; orders: SellerOrder[]; reload: () => void }

type Filter = 'all' | 'unpaid' | 'paid' | 'pickedUp' | 'check' | 'cancelled'
const FILTERS: { key: Filter; label: string }[] = [
  { key: 'all', label: '전체' },
  { key: 'unpaid', label: '미입금' },
  { key: 'paid', label: '입금 확인' },
  { key: 'pickedUp', label: '수령 완료' },
  { key: 'check', label: '확인 필요' },
  { key: 'cancelled', label: '취소' },
]

function matches(o: SellerOrder, f: Filter): boolean {
  switch (f) {
    case 'all': return o.active || (o.refundRequired && !o.refundedAt)
    case 'unpaid': return o.active && !o.paid
    case 'paid': return o.active && o.paid
    case 'pickedUp': return o.active && o.pickedUp
    case 'check': return o.commentDiffers || o.reviewCount > 0 || (o.refundRequired && !o.refundedAt)
    case 'cancelled': return !o.active
  }
}

/** 주문 목록: 구매자 1명 = 주문 1건 (댓글 합계, 13-5-3). 줄을 누르면 상세·처리 버튼 */
export default function OrdersTab({ groupBuy, orders, reload }: Props) {
  const [filter, setFilter] = useState<Filter>('all')
  const [query, setQuery] = useState('')
  const [open, setOpen] = useState<number | null>(null)
  const [error, setError] = useState<string | null>(null)
  const products = groupBuy.products

  const shown = useMemo(() => orders.filter((o) => matches(o, filter)).filter((o) => {
    const q = query.trim()
    return !q || [o.bandName, o.depositorName, o.nickname, o.unitAddress, o.memo, String(o.orderNo)].some((v) => v?.includes(q))
  }), [orders, filter, query])

  const qty = (o: SellerOrder, productId: number) => o.items.filter((i) => i.productId === productId).reduce((s, i) => s + i.quantity, 0)
  const active = shown.filter((o) => o.active)

  return (
    <div>
      <div className="row mb">
        <div className="segmented-small">
          {FILTERS.map((f) => (
            <button key={f.key} className={`btn small${filter === f.key ? ' primary' : ''}`} onClick={() => setFilter(f.key)}>
              {f.label} ({orders.filter((o) => matches(o, f.key)).length})
            </button>
          ))}
        </div>
        <input type="text" placeholder="밴드 이름·입금자명·동호수·메모 검색" value={query} onChange={(e) => setQuery(e.target.value)} style={{ flex: '1 1 240px', minWidth: 0 }} />
      </div>
      <ErrorBox message={error} />
      {shown.length === 0 && <p className="muted">표시할 주문이 없습니다. 댓글이 오면 자동으로 생깁니다.</p>}
      {shown.length > 0 && (
        <div className="table-wrap">
          <table className="grid stack">
            <thead>
              <tr>
                <th>번호</th><th>밴드 이름</th>
                {products.map((p) => <th key={p.id} title={p.displayName}>{p.no}번 {p.name}{p.sizeText ? ` ${p.sizeText}` : ''}</th>)}
                <th>금액</th><th>입금</th><th>수령</th><th>상태</th><th>주문 시각</th><th></th>
              </tr>
            </thead>
            <tbody>
              {shown.map((o) => (
                <Fragment key={o.id}>
                  <tr className={`grid-row${open === o.id ? ' open' : ''}${o.active ? '' : ' dim'}`} onClick={() => setOpen(open === o.id ? null : o.id)} style={{ cursor: 'pointer' }}>
                    <td className="stack-title">{o.orderNo}</td>
                    <td data-label="밴드 이름" style={{ textAlign: 'left' }}>
                      <b>{o.bandName}</b>
                      {o.memo && <span className="sub">{o.memo}</span>}
                    </td>
                    {products.map((p) => <td key={p.id} data-label={`${p.no}번`}>{qty(o, p.id) || ''}</td>)}
                    <td data-label="금액">{won(o.expectedAmount)}</td>
                    <td data-label="입금">{o.paid ? <span style={{ color: 'var(--ok)' }}>✓ {o.paidDepositorName}</span> : o.active ? <span className="warn">미입금</span> : '-'}</td>
                    <td data-label="수령">{o.pickedUp ? '✓' : ''}</td>
                    <td data-label="상태">
                      <StatusBadge status={o.status} label={o.statusLabel} />
                      {o.commentDiffers && <span className="badge badge-SUGGESTED" style={{ marginLeft: 4 }}>댓글과 다름</span>}
                      {o.reviewCount > 0 && <span className="badge badge-CHECK" style={{ marginLeft: 4 }}>확인 필요 {o.reviewCount}</span>}
                      {o.manual && <span className="badge badge-DRAFT" style={{ marginLeft: 4 }}>직접 고침</span>}
                      {o.refundRequired && !o.refundedAt && <span className="badge badge-CANCELLED" style={{ marginLeft: 4 }}>환불 필요</span>}
                    </td>
                    <td data-label="주문 시각" className="small">{shortTime(o.orderedAt)}</td>
                    <td className="small muted">{open === o.id ? '접기' : '펼치기'}</td>
                  </tr>
                  {open === o.id && (
                    <tr className="detail stack-detail">
                      <td colSpan={products.length + 8}>
                        <div className="detail-inner">
                          <OrderDetail groupBuy={groupBuy} order={o} reload={reload} onError={setError} />
                        </div>
                      </td>
                    </tr>
                  )}
                </Fragment>
              ))}
            </tbody>
            <tfoot>
              <tr className="hide-mobile">
                <td>합계</td><td>{active.length}건</td>
                {products.map((p) => <td key={p.id}>{active.reduce((s, o) => s + qty(o, p.id), 0) || ''}</td>)}
                <td>{won(active.reduce((s, o) => s + o.expectedAmount, 0))}</td>
                <td colSpan={5}></td>
              </tr>
            </tfoot>
          </table>
        </div>
      )}
    </div>
  )
}

function OrderDetail({ groupBuy, order: o, reload, onError }: {
  groupBuy: GroupBuy; order: SellerOrder; reload: () => void; onError: (message: string | null) => void
}) {
  const base = `/api/group-buys/${groupBuy.id}/orders/${o.id}`
  const [mode, setMode] = useState<'none' | 'edit' | 'paid'>('none')
  const [busy, setBusy] = useState(false)

  async function run(fn: () => Promise<unknown>) {
    if (busy) return
    setBusy(true)
    onError(null)
    try {
      await fn()
      setMode('none')
      reload()
    } catch (e) {
      onError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  const sellerCancelled = o.cancelledBy === 'SELLER'
  const canFollow = (o.commentDiffers || o.manual) && !o.paid && !o.pickedUp && !o.refundedAt && o.commentItems.length > 0

  return (
    <div>
      <div className="row" style={{ alignItems: 'flex-start', gap: 24 }}>
        <div className="grow" style={{ minWidth: 260 }}>
          <div><b>주문</b> {o.items.length ? itemsText(o.items) : '없음'} · {won(o.expectedAmount)}</div>
          <div className="small muted">닉네임 {o.nickname ?? '-'} · 동·호수 {o.unitAddress ?? '-'} · 입금자명 {o.depositorName ?? '-'}</div>
          {o.memo && <div className="small">메모: {o.memo}</div>}
          {o.commentDiffers && (
            <div className="warn-box small">
              {T.differs} 댓글 합계: <b>{o.commentItems.length ? itemsText(o.commentItems) : '없음 (모두 취소)'}</b>
              <div>{T.differsWhy(o.paid, o.pickedUp, o.manual, sellerCancelled)}</div>
            </div>
          )}
          {o.reviewCount > 0 && <div className="warn-box small">{T.reviewOnOrder(o.reviewCount)}</div>}
          {o.payments.length > 0 && (
            <div className="small mt">
              <b>입금 기록</b>
              {o.payments.map((p, i) => (
                <div key={i} className={p.cancelledAt ? 'muted' : ''}>
                  {p.depositorName} {won(p.amount)} · {p.manual ? '직접 확정' : '거래내역'} · {dateTime(p.confirmedAt)}{p.cancelledAt ? ` (취소 ${dateTime(p.cancelledAt)})` : ''}
                </div>
              ))}
            </div>
          )}
        </div>
        {o.changes.length > 0 && (
          <div className="small" style={{ flex: '1 1 260px' }}>
            <b>바뀐 기록</b>
            {o.changes.slice(-8).map((c, i) => (
              <div key={i} className="change-log">{dateTime(c.changedAt)} · {c.changedBy === 'COMMENT' ? '댓글' : '판매자'} · {c.summary}</div>
            ))}
          </div>
        )}
      </div>

      <div className="row mt">
        {o.active && !o.paid && !o.pickedUp && <button className="btn small" onClick={() => setMode(mode === 'edit' ? 'none' : 'edit')}>직접 고치기</button>}
        {canFollow && <button className="btn small primary" disabled={busy} onClick={() => run(() => api.post(`${base}/follow-comments`))}>댓글대로 맞추기</button>}
        {o.active && !o.paid && <button className="btn small" onClick={() => setMode(mode === 'paid' ? 'none' : 'paid')}>입금 확인 (직접)</button>}
        {o.paid && !o.refundedAt && <button className="btn small" disabled={busy} onClick={() => confirm(T.confirmUnconfirmPaid) && run(() => api.post(`/api/group-buys/${groupBuy.id}/orders/${o.id}/unconfirm-paid`))}>입금 확정 취소</button>}
        {o.active && !o.pickedUp && <button className="btn small danger" disabled={busy} onClick={() => confirm(T.confirmCancel(o.orderNo, o.paid)) && run(() => api.post(`${base}/cancel`))}>주문 취소</button>}
        {o.refundRequired && !o.refundedAt && <button className="btn small ok" disabled={busy} onClick={() => run(() => api.post(`${base}/refunded`))}>환불 완료</button>}
      </div>

      {mode === 'edit' && <EditForm groupBuy={groupBuy} order={o} busy={busy} onSave={(body) => run(() => api.put(base, body))} />}
      {mode === 'paid' && <ManualPaidForm order={o} busy={busy} onSave={(body) => run(() => api.post(`/api/group-buys/${groupBuy.id}/orders/${o.id}/manual-paid`, body))} />}
    </div>
  )
}

function EditForm({ groupBuy, order, busy, onSave }: {
  groupBuy: GroupBuy; order: SellerOrder; busy: boolean; onSave: (body: unknown) => void
}) {
  const [quantities, setQuantities] = useState<Record<number, string>>(() =>
    Object.fromEntries(groupBuy.products.map((p) => [p.id, String(order.items.filter((i) => i.productId === p.id).reduce((s, i) => s + i.quantity, 0) || '')])))
  const [depositorName, setDepositorName] = useState(order.depositorName ?? '')
  const [nickname, setNickname] = useState(order.nickname ?? '')
  const [unitAddress, setUnitAddress] = useState(order.unitAddress ?? '')
  const [memo, setMemo] = useState(order.memo ?? '')
  return (
    <div className="edit-box mt">
      <p className="small muted">{T.editHelp}</p>
      <div className="edit-items">
        {groupBuy.products.map((p) => (
          <label key={p.id} className="edit-item">
            <span className="grow">{p.no}번 {p.displayName} <span className="muted small">{won(p.unitPrice)}</span></span>
            <input type="number" min={0} max={9999} value={quantities[p.id] ?? ''} onChange={(e) => setQuantities({ ...quantities, [p.id]: e.target.value })} />
          </label>
        ))}
      </div>
      <div className="edit-fields mt">
        <label className="field"><span>입금자명</span><input type="text" value={depositorName} maxLength={100} onChange={(e) => setDepositorName(e.target.value)} /></label>
        <label className="field"><span>닉네임</span><input type="text" value={nickname} maxLength={200} onChange={(e) => setNickname(e.target.value)} /></label>
        <label className="field"><span>동·호수</span><input type="text" value={unitAddress} maxLength={100} onChange={(e) => setUnitAddress(e.target.value)} /></label>
        <label className="field wide-field"><span>메모</span><input type="text" value={memo} maxLength={1000} onChange={(e) => setMemo(e.target.value)} /></label>
      </div>
      <button className="btn primary small" disabled={busy} onClick={() => onSave({
        items: groupBuy.products.map((p) => ({ productId: p.id, quantity: Number(quantities[p.id] || 0) })),
        depositorName, nickname, unitAddress, memo,
      })}>저장</button>
    </div>
  )
}

function ManualPaidForm({ order, busy, onSave }: { order: SellerOrder; busy: boolean; onSave: (body: unknown) => void }) {
  const [name, setName] = useState(order.depositorName ?? order.nickname ?? '')
  const [amount, setAmount] = useState(String(order.expectedAmount))
  return (
    <div className="edit-box mt">
      <p className="small muted">{T.manualPaidHelp}</p>
      <div className="row">
        <label className="field" style={{ width: 200 }}><span>입금자명</span><input type="text" value={name} maxLength={200} onChange={(e) => setName(e.target.value)} /></label>
        <label className="field" style={{ width: 160 }}><span>입금액(원)</span><input type="number" min={0} value={amount} onChange={(e) => setAmount(e.target.value)} /></label>
        <button className="btn primary small" disabled={busy || !name.trim()} onClick={() => {
          if (!/^\d+$/.test(amount)) { alert(T.manualAmountInvalid); return }
          onSave({ depositorName: name.trim(), amount: Number(amount) })
        }}>입금 확인</button>
      </div>
    </div>
  )
}
