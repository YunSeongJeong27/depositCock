import { useMemo, useState } from 'react'
import { api, errorMessage, itemsText, won } from '../../api'
import { ErrorBox } from '../../components/Ui'
import { orderText as T } from '../../texts/orders'
import type { GroupBuy, SellerOrder } from '../../types'

interface Props { groupBuy: GroupBuy; orders: SellerOrder[]; reload: () => void }

/** 수령 체크 (v1 그대로): 미입금이면 경고. 수령 방법(픽업·배송)은 1차에서 나누지 않는다 (13-5-7) */
export default function PickupTab({ groupBuy, orders, reload }: Props) {
  const [query, setQuery] = useState('')
  const [hideDone, setHideDone] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const shown = useMemo(() => orders.filter((o) => o.active)
    .filter((o) => !hideDone || !o.pickedUp)
    .filter((o) => {
      const q = query.trim()
      return !q || [o.bandName, o.depositorName, o.nickname, o.unitAddress, String(o.orderNo)].some((v) => v?.includes(q))
    }), [orders, query, hideDone])

  async function toggle(o: SellerOrder) {
    if (!o.pickedUp && !o.paid && !confirm(T.confirmPickupUnpaid(o.bandName))) return
    setError(null)
    try {
      await api.post(`/api/group-buys/${groupBuy.id}/orders/${o.id}/picked-up`, { pickedUp: !o.pickedUp })
      reload()
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  return (
    <div>
      <div className="row mb">
        <input type="text" placeholder="밴드 이름·입금자명·동호수 검색" value={query} onChange={(e) => setQuery(e.target.value)} style={{ flex: '1 1 280px', minWidth: 0 }} />
        <label className="check"><input type="checkbox" checked={hideDone} onChange={(e) => setHideDone(e.target.checked)} /> 수령 완료 숨기기</label>
      </div>
      <ErrorBox message={error} />
      {shown.map((o) => (
        <div key={o.id} className="card row between" style={{ padding: 12, borderColor: o.pickedUp ? 'var(--ok)' : undefined }}>
          <div className="grow">
            <b>{o.orderNo}. {o.bandName}</b>
            <div className="small">{itemsText(o.items)} · {won(o.expectedAmount)}</div>
            <div className="small">
              {o.paid ? <span style={{ color: 'var(--ok)' }}>입금 확인됨</span> : <span style={{ color: 'var(--danger)', fontWeight: 700 }}>⚠ 미입금</span>}
              {o.memo && <span className="muted"> · {o.memo}</span>}
            </div>
          </div>
          <button className={`btn ${o.pickedUp ? 'ok' : ''}`} onClick={() => toggle(o)} style={{ minWidth: 96 }}>
            {o.pickedUp ? '수령 ✓' : '수령 체크'}
          </button>
        </div>
      ))}
      {shown.length === 0 && <p className="muted">표시할 주문이 없습니다.</p>}
    </div>
  )
}
