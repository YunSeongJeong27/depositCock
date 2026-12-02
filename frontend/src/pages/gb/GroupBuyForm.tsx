import { useMemo, useState, type FormEvent } from 'react'
import { CopyButton, ErrorBox } from '../../components/Ui'
import { groupBuyText as T } from '../../texts/groupBuy'
import type { GroupBuy } from '../../types'

/** 상품 한 줄 입력값. autoKeywords: 판매자가 문구를 아직 안 건드려서 상품 이름을 따라 바뀌는지 */
export interface ProductInput {
  id: number | null
  key: string
  name: string
  sizeText: string
  unitPrice: string
  stockLimit: string
  keywords: string[]
  autoKeywords: boolean
}

export interface GroupBuyFormValues {
  title: string
  closeAt: string
  numberKeywords: boolean
  bankName: string
  accountNumber: string
  accountHolder: string
  adminNames: string
  products: ProductInput[]
}

let seq = 0
const newKey = () => `p${++seq}`

/** 상품 이름으로 만든 처음 문구: 이름, 띄어쓰기를 뺀 이름 (13-5-1) */
export function defaultKeywords(name: string): string[] {
  const trimmed = name.trim()
  if (!trimmed) return []
  const squashed = trimmed.replace(/\s+/g, '')
  return squashed === trimmed ? [trimmed] : [trimmed, squashed]
}

export function emptyProduct(): ProductInput {
  return { id: null, key: newKey(), name: '', sizeText: '', unitPrice: '', stockLimit: '', keywords: [], autoKeywords: true }
}

export function valuesFrom(g: GroupBuy): GroupBuyFormValues {
  return {
    title: g.title,
    closeAt: g.closeAt ? g.closeAt.slice(0, 16) : '',
    numberKeywords: g.numberKeywords,
    bankName: g.bankName ?? '',
    accountNumber: g.accountNumber ?? '',
    accountHolder: g.accountHolder ?? '',
    adminNames: g.adminNames ?? '',
    products: g.products.map((p) => ({
      id: p.id, key: newKey(), name: p.name, sizeText: p.sizeText ?? '', unitPrice: String(p.unitPrice),
      stockLimit: p.stockLimit == null ? '' : String(p.stockLimit), keywords: p.keywords, autoKeywords: false,
    })),
  }
}

/** 서버로 보낼 본문 (bandKey·postKey 는 등록 화면이 더한다) */
export function requestBody(v: GroupBuyFormValues) {
  return {
    title: v.title.trim(),
    closeAt: v.closeAt ? v.closeAt + ':00' : null,
    numberKeywords: v.numberKeywords,
    bankName: v.bankName,
    accountNumber: v.accountNumber,
    accountHolder: v.accountHolder,
    adminNames: v.adminNames,
    products: v.products.map((p) => ({
      id: p.id,
      name: p.name.trim(),
      sizeText: p.sizeText.trim() || null,
      unitPrice: Number(p.unitPrice || 0),
      stockLimit: p.stockLimit ? Number(p.stockLimit) : null,
      keywords: p.keywords,
    })),
  }
}

const compact = (s: string) => s.replace(/\s+/g, '').toLowerCase()

/** 주문 방법 안내 문구 미리보기 (서버 OrderGuide 와 같은 모양) */
function guideText(v: GroupBuyFormValues): string {
  const products = v.products.filter((p) => p.name.trim())
  const label = (p: ProductInput) => `${p.name.trim()}${p.sizeText.trim() ? ' ' + p.sizeText.trim() : ''}`
  const price = (p: ProductInput) => `${Number(p.unitPrice || 0).toLocaleString('ko-KR')}원`
  const lines = ['📌 주문 방법']
  if (products.length <= 1) {
    lines.push('댓글에 수량을 적어 주세요. 바로 주문 접수됩니다.', '예) 2개')
  } else if (v.numberKeywords) {
    lines.push('댓글에 상품 번호와 수량을 적어 주세요. 바로 주문 접수됩니다.', '예) 1번 2개 / 2번 1개')
  } else {
    lines.push('댓글에 상품 이름과 수량을 적어 주세요. 바로 주문 접수됩니다.', `예) ${products[0].name.trim()} 2개 / ${products[1].name.trim()} 1개`)
  }
  products.forEach((p, i) => lines.push(`${products.length > 1 && v.numberKeywords ? `${i + 1}번 ` : ''}${label(p)} ${price(p)}`))
  return lines.join('\n')
}

interface Props {
  initial: GroupBuyFormValues
  submitLabel: string
  onSubmit: (values: GroupBuyFormValues) => Promise<void>
  onCancel?: () => void
}

/** 공구 정보·상품·자동 인식 문구 입력 (등록·수정 공통, 2026-12-02 Q2) */
export default function GroupBuyForm({ initial, submitLabel, onSubmit, onCancel }: Props) {
  const [v, setV] = useState<GroupBuyFormValues>(initial)
  const [drafts, setDrafts] = useState<Record<string, string>>({})
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const set = <K extends keyof GroupBuyFormValues>(key: K, value: GroupBuyFormValues[K]) => setV({ ...v, [key]: value })
  const setProduct = (key: string, change: Partial<ProductInput>) =>
    setV({ ...v, products: v.products.map((p) => (p.key === key ? { ...p, ...change } : p)) })

  const shared = useMemo(() => {
    const owners = new Map<string, { shown: string; nos: number[] }>()
    v.products.forEach((p, i) => p.keywords.forEach((k) => {
      const c = compact(k)
      if (!c) return
      const entry = owners.get(c) ?? { shown: k, nos: [] }
      if (!entry.nos.includes(i + 1)) entry.nos.push(i + 1)
      owners.set(c, entry)
    }))
    return [...owners.values()].filter((e) => e.nos.length > 1)
  }, [v.products])

  function addKeyword(p: ProductInput) {
    const word = (drafts[p.key] ?? '').trim()
    if (!word) return
    if (!p.keywords.some((k) => compact(k) === compact(word))) setProduct(p.key, { keywords: [...p.keywords, word], autoKeywords: false })
    setDrafts({ ...drafts, [p.key]: '' })
  }

  function move(index: number, delta: number) {
    const next = [...v.products]
    const [item] = next.splice(index, 1)
    next.splice(index + delta, 0, item)
    set('products', next)
  }

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (busy) return
    setBusy(true)
    setError(null)
    try {
      await onSubmit(v)
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err))
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit}>
      <div className="card">
        <label className="field"><span>공구 제목 *</span>
          <input type="text" value={v.title} onChange={(e) => set('title', e.target.value)} required maxLength={200} />
        </label>
        <label className="field" style={{ maxWidth: 280 }}><span>마감 일시 (선택)</span>
          <input type="datetime-local" value={v.closeAt} onChange={(e) => set('closeAt', e.target.value)} />
        </label>
        <p className="small muted">{T.closeAtHelp}</p>
      </div>

      <div className="card">
        <h3>상품</h3>
        <p className="small muted">{T.productsHelp}</p>
        <label className="check"><input type="checkbox" checked={v.numberKeywords} onChange={(e) => set('numberKeywords', e.target.checked)} /> {T.numberKeywords}</label>
        {v.products.map((p, i) => (
          <div key={p.key} className="product-edit">
            <div className="row" style={{ alignItems: 'flex-end' }}>
              <div className="product-no">{i + 1}번</div>
              <label className="field grow" style={{ minWidth: 160 }}><span>상품 이름 *</span>
                <input type="text" value={p.name} maxLength={200} required
                  onChange={(e) => setProduct(p.key, { name: e.target.value, ...(p.autoKeywords ? { keywords: defaultKeywords(e.target.value) } : {}) })} />
              </label>
              <label className="field" style={{ width: 120 }}><span>용량 (선택)</span>
                <input type="text" value={p.sizeText} maxLength={50} placeholder="1.5KG" onChange={(e) => setProduct(p.key, { sizeText: e.target.value })} />
              </label>
              <label className="field" style={{ width: 130 }}><span>가격(원) *</span>
                <input type="number" min={0} value={p.unitPrice} required onChange={(e) => setProduct(p.key, { unitPrice: e.target.value })} />
              </label>
              <label className="field" style={{ width: 120 }}><span>준비 수량 (선택)</span>
                <input type="number" min={1} value={p.stockLimit} onChange={(e) => setProduct(p.key, { stockLimit: e.target.value })} />
              </label>
              <div className="row field" style={{ gap: 4 }}>
                <button type="button" className="btn small" disabled={i === 0} onClick={() => move(i, -1)} aria-label="위로">↑</button>
                <button type="button" className="btn small" disabled={i === v.products.length - 1} onClick={() => move(i, 1)} aria-label="아래로">↓</button>
                <button type="button" className="btn small danger" disabled={v.products.length === 1}
                  onClick={() => set('products', v.products.filter((x) => x.key !== p.key))}>삭제</button>
              </div>
            </div>
            <div className="keywords">
              <span className="small" style={{ fontWeight: 600 }}>자동 인식 문구</span>
              {v.numberKeywords && <span className="chip chip-fixed" title="상품 번호 (자동)">{i + 1}번</span>}
              {p.keywords.map((k) => (
                <span key={k} className="chip">{k}
                  <button type="button" className="chip-x" aria-label={`${k} 지우기`}
                    onClick={() => setProduct(p.key, { keywords: p.keywords.filter((x) => x !== k), autoKeywords: false })}>×</button>
                </span>
              ))}
              <input type="text" className="keyword-input" placeholder={T.keywordPlaceholder} maxLength={100} value={drafts[p.key] ?? ''}
                onChange={(e) => setDrafts({ ...drafts, [p.key]: e.target.value })}
                onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); addKeyword(p) } }} />
              <button type="button" className="btn small" onClick={() => addKeyword(p)}>추가</button>
            </div>
          </div>
        ))}
        <button type="button" className="btn mt" onClick={() => set('products', [...v.products, emptyProduct()])}>+ 상품 추가</button>
        <p className="small muted mt">{T.sizeHelp}</p>
        <p className="small muted">{T.keywordsHelp}</p>
        {shared.map((s) => <div key={s.shown} className="warn-box small">{T.sharedKeyword(s.shown, s.nos)}</div>)}
      </div>

      <div className="card">
        <div className="row between"><h3>{T.guideTitle}</h3><CopyButton text={guideText(v)} /></div>
        <p className="small muted">{T.guideHelp}</p>
        <pre className="guide-box">{guideText(v)}</pre>
      </div>

      <div className="card">
        <h3>입금 계좌</h3>
        <p className="small muted">{T.accountHelp}</p>
        <div className="edit-fields">
          <label className="field"><span>은행</span><input type="text" value={v.bankName} maxLength={50} onChange={(e) => set('bankName', e.target.value)} /></label>
          <label className="field"><span>계좌번호</span><input type="text" value={v.accountNumber} maxLength={50} onChange={(e) => set('accountNumber', e.target.value)} /></label>
          <label className="field"><span>예금주</span><input type="text" value={v.accountHolder} maxLength={50} onChange={(e) => set('accountHolder', e.target.value)} /></label>
        </div>
        <label className="field"><span>집계에서 뺄 관리자 닉네임 (선택)</span>
          <input type="text" value={v.adminNames} maxLength={500} onChange={(e) => set('adminNames', e.target.value)} />
        </label>
        <p className="small muted">{T.adminNamesHelp}</p>
      </div>

      <ErrorBox message={error} />
      <div className="row sticky-bottom">
        <button className="btn primary" disabled={busy}>{busy ? '저장 중…' : submitLabel}</button>
        {onCancel && <button type="button" className="btn" onClick={onCancel}>취소</button>}
      </div>
    </form>
  )
}
