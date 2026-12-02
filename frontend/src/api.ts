// 입금콕 서버(판매자 PC 안 127.0.0.1) API 호출. 로그인 없음 (판매자 한 명, docs/v2/design.md 13-2)
import { commonText } from './texts/common'

/** 서버 오류 응답: message = detail (화면에 보여줄 문구), code = 서버 ErrorCode 이름 */
export class ApiError extends Error {
  status: number
  body: any
  code: string | null
  constructor(status: number, message: string, body: any) {
    super(message)
    this.status = status
    this.body = body
    this.code = body && typeof body === 'object' && typeof body.code === 'string' ? body.code : null
  }
}

// 모든 요청에 붙이는 헤더. 서버(LocalOnlyFilter)는 이 헤더가 없는 /api 요청을 거부한다.
// 판매자 브라우저에 열린 다른 웹사이트가 입금콕을 몰래 부르지 못하게 하는 장치 (13-5-9)
const APP_HEADER = { 'X-Requested-With': 'depositcock' }

async function send(method: string, url: string, body?: unknown): Promise<Response> {
  const headers: Record<string, string> = { ...APP_HEADER }
  const init: RequestInit = { method, headers }
  if (body instanceof FormData) {
    init.body = body
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    init.body = JSON.stringify(body)
  }
  try {
    return await fetch(url, init)
  } catch {
    throw new ApiError(0, commonText.serverDown, null)
  }
}

async function request<T>(method: string, url: string, body?: unknown): Promise<T> {
  const res = await send(method, url, body)
  const text = await res.text()
  let data: any = null
  if (text) {
    try {
      data = JSON.parse(text)
    } catch {
      data = text
    }
  }
  if (!res.ok) {
    const message = (data && typeof data === 'object' && (data.detail || data.message)) || commonText.requestFailed(res.status)
    throw new ApiError(res.status, message, data)
  }
  return data as T
}

export const api = {
  get: <T>(url: string) => request<T>('GET', url),
  post: <T>(url: string, body?: unknown) => request<T>('POST', url, body),
  put: <T>(url: string, body?: unknown) => request<T>('PUT', url, body),
  del: <T>(url: string) => request<T>('DELETE', url),
}

/** 파일 내려받기 (엑셀). 전용 헤더가 필요해서 링크 대신 fetch 로 받는다 */
export async function download(url: string, fallbackName: string) {
  const res = await send('GET', url)
  if (!res.ok) {
    let data: any = null
    try {
      data = await res.json()
    } catch {
      // 본문이 JSON 이 아님
    }
    throw new ApiError(res.status, data?.detail ?? commonText.requestFailed(res.status), data)
  }
  const blob = await res.blob()
  const disposition = res.headers.get('Content-Disposition') ?? ''
  const match = /filename\*=UTF-8''([^;]+)/.exec(disposition)
  const name = match ? decodeURIComponent(match[1]) : fallbackName
  const link = document.createElement('a')
  link.href = URL.createObjectURL(blob)
  link.download = name
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(link.href), 1000)
}

export function errorMessage(e: unknown): string {
  if (e instanceof ApiError) return e.message
  if (e instanceof Error) return e.message
  return String(e)
}

/** 상품·수량 한 줄: "양념게장 1.5KG 2개, 간장게장 1.5KG 1개" (서버 CustomerOrder.itemsText 와 같은 모양) */
export function itemsText(items: { productName: string; quantity: number }[]): string {
  return items.map((i) => `${i.productName} ${i.quantity}개`).join(', ')
}

export function won(n: number | null | undefined): string {
  if (n === null || n === undefined) return '-'
  return n.toLocaleString('ko-KR') + '원'
}

export function dateTime(s: string | null | undefined): string {
  if (!s) return '-'
  const d = new Date(s)
  if (isNaN(d.getTime())) return s
  return d.toLocaleString('ko-KR', { month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit' })
}

/** 표용 짧은 시각: "12/2 16:42" */
export function shortTime(s: string | null | undefined): string {
  if (!s) return '-'
  const d = new Date(s)
  if (isNaN(d.getTime())) return s
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getMonth() + 1}/${d.getDate()} ${p(d.getHours())}:${p(d.getMinutes())}`
}

/** "3분 전" 같은 지난 시간 */
export function ago(s: string | null | undefined): string {
  if (!s) return '-'
  const d = new Date(s)
  if (isNaN(d.getTime())) return s
  const minutes = Math.floor((Date.now() - d.getTime()) / 60000)
  if (minutes < 1) return '방금'
  if (minutes < 60) return `${minutes}분 전`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours}시간 전`
  return shortTime(s)
}

/** 브라우저 저장소 읽기 (막혀 있으면 null). 화면 편의용 값만 둔다 */
export function storageGet(key: string): string | null {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

export function storageSet(key: string, value: string) {
  try {
    localStorage.setItem(key, value)
  } catch {
    // 저장 못 해도 화면은 동작한다
  }
}

export async function copyText(text: string): Promise<boolean> {
  try {
    await navigator.clipboard.writeText(text)
    return true
  } catch {
    const area = document.createElement('textarea')
    area.value = text
    document.body.appendChild(area)
    area.select()
    const ok = document.execCommand('copy')
    document.body.removeChild(area)
    return ok
  }
}

/** 이름 비교용: 공백을 모두 지운다 */
export function squash(v: string | null | undefined): string {
  return (v ?? '').replace(/\s+/g, '')
}
