import { useEffect, useState } from 'react'
import { api, errorMessage } from '../api'
import { ErrorBox } from '../components/Ui'
import { settingsText as T } from '../texts/settings'
import type { AppInfo, AppSettings, BandInfo } from '../types'
import BankSettings from './BankSettings'

const SYNC_OPTIONS = [30, 60, 120, 300, 600, 1800, 3600]
const syncLabel = (s: number) => (s < 60 ? `${s}초` : `${s / 60}분`)

/** 설정: 밴드 연결(토큰), 새 댓글 가져오기 주기, 확인 댓글 문구, 입금 대조 은행 설정, 프로그램 정보 (13-5-6) */
export default function SettingsPage({ onChanged }: { onChanged: () => void }) {
  const [settings, setSettings] = useState<AppSettings | null>(null)
  const [info, setInfo] = useState<AppInfo | null>(null)
  const [error, setError] = useState<string | null>(null)

  const load = () => {
    api.get<AppSettings>('/api/settings').then(setSettings).catch((e) => setError(errorMessage(e)))
    api.get<AppInfo>('/api/app/info').then(setInfo).catch(() => undefined)
  }
  useEffect(load, [])

  if (!settings) return <div className="page-loading">{error ?? '불러오는 중…'}</div>

  return (
    <div>
      <h1>설정</h1>
      <ErrorBox message={error} />
      <BandConnection settings={settings} onSaved={() => { load(); onChanged() }} />
      <SyncSettings settings={settings} onSaved={setSettings} />
      <ReplySettings settings={settings} onSaved={setSettings} />
      <BankSettings />
      {info && <AppSection info={info} />}
    </div>
  )
}

function BandConnection({ settings, onSaved }: { settings: AppSettings; onSaved: () => void }) {
  const [token, setToken] = useState('')
  const [bands, setBands] = useState<BandInfo[] | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function save() {
    setBusy(true)
    setError(null)
    try {
      const res = await api.put<{ userName: string; bands: BandInfo[] }>('/api/settings/band-token', { token })
      setBands(res.bands)
      setToken('')
      onSaved()
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(false)
    }
  }

  async function disconnect() {
    if (!confirm(T.confirmDisconnect)) return
    await api.del('/api/settings/band-token').catch((e) => setError(errorMessage(e)))
    setBands(null)
    onSaved()
  }

  return (
    <div className="card">
      <h3>밴드 연결</h3>
      {settings.bandConnected
        ? <div className="success-box">{T.connected(settings.bandUserName ?? '')} · 토큰 {settings.tokenMasked}</div>
        : <div className="warn-box">아직 연결하지 않았습니다.</div>}
      <ol className="small howto-steps">{T.tokenHelp.map((s) => <li key={s}>{s}</li>)}</ol>
      <p className="small" style={{ color: 'var(--warn)' }}>{T.tokenWarning}</p>
      <label className="field"><span>{settings.bandConnected ? '새 토큰으로 바꾸기' : '밴드 토큰'}</span>
        <input type="password" autoComplete="off" value={token} onChange={(e) => setToken(e.target.value)} />
      </label>
      <ErrorBox message={error} />
      <div className="row">
        <button className="btn primary" disabled={!token.trim() || busy} onClick={save}>{busy ? '확인 중…' : '연결 확인하고 저장'}</button>
        {settings.bandConnected && <button className="btn danger" onClick={disconnect}>연결 끊기</button>}
      </div>
      {bands && (
        <div className="small mt">
          권한을 준 밴드: {bands.length === 0 ? '없음 (밴드 계정 연동에서 공구 밴드를 골라 주세요)' : bands.map((b) => b.name).join(', ')}
        </div>
      )}
    </div>
  )
}

function SyncSettings({ settings, onSaved }: { settings: AppSettings; onSaved: (s: AppSettings) => void }) {
  const [sync, setSync] = useState(settings.syncIntervalSeconds)
  const [call, setCall] = useState(String(settings.callIntervalSeconds))
  const [advanced, setAdvanced] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [saved, setSaved] = useState(false)

  async function save() {
    setError(null)
    setSaved(false)
    try {
      onSaved(await api.put<AppSettings>('/api/settings/sync', { syncIntervalSeconds: sync, callIntervalSeconds: Number(call) }))
      setSaved(true)
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  return (
    <div className="card">
      <h3>새 댓글 가져오기</h3>
      <p className="small muted">{T.syncHelp}</p>
      <div className="row">
        <label className="field" style={{ width: 200 }}><span>가져오는 주기</span>
          <select value={sync} onChange={(e) => setSync(Number(e.target.value))}>
            {SYNC_OPTIONS.map((s) => <option key={s} value={s}>{syncLabel(s)}마다</option>)}
          </select>
        </label>
        <button type="button" className="link-button" onClick={() => setAdvanced(!advanced)}>고급 설정</button>
      </div>
      {advanced && (
        <>
          <label className="field" style={{ width: 200 }}><span>밴드 API 호출 간격(초)</span>
            <input type="number" min={1} max={60} value={call} onChange={(e) => setCall(e.target.value)} />
          </label>
          <p className="small muted">{T.callIntervalHelp}</p>
        </>
      )}
      <ErrorBox message={error} />
      <div className="row">
        <button className="btn primary" onClick={save}>저장</button>
        {saved && <span className="small" style={{ color: 'var(--ok)' }}>저장했습니다.</span>}
      </div>
    </div>
  )
}

function ReplySettings({ settings, onSaved }: { settings: AppSettings; onSaved: (s: AppSettings) => void }) {
  const [v, setV] = useState({
    orderEnabled: settings.replyOrderEnabled, orderTemplate: settings.replyOrderTemplate,
    cancelEnabled: settings.replyCancelEnabled, cancelTemplate: settings.replyCancelTemplate,
    paidEnabled: settings.replyPaidEnabled, paidTemplate: settings.replyPaidTemplate,
  })
  const [error, setError] = useState<string | null>(null)
  const [saved, setSaved] = useState(false)

  async function save() {
    setError(null)
    setSaved(false)
    try {
      onSaved(await api.put<AppSettings>('/api/settings/replies', v))
      setSaved(true)
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  const block = (label: string, enabled: 'orderEnabled' | 'cancelEnabled' | 'paidEnabled',
                 template: 'orderTemplate' | 'cancelTemplate' | 'paidTemplate', preview: string) => (
    <div className="reply-setting">
      <label className="check"><input type="checkbox" checked={v[enabled]} onChange={(e) => setV({ ...v, [enabled]: e.target.checked })} /> <b>{label}</b> 만들기</label>
      <textarea className="reply-text" value={v[template]} maxLength={1000} onChange={(e) => setV({ ...v, [template]: e.target.value })} disabled={!v[enabled]} />
      <div className="small muted">{T.preview}: {preview}</div>
    </div>
  )

  return (
    <div className="card">
      <h3>확인 댓글 문구</h3>
      <p className="small muted">{T.repliesHelp}</p>
      {block('주문 확인', 'orderEnabled', 'orderTemplate', settings.replyOrderPreview)}
      {block('주문 취소 확인', 'cancelEnabled', 'cancelTemplate', settings.replyCancelPreview)}
      {block('입금 확인', 'paidEnabled', 'paidTemplate', settings.replyPaidPreview)}
      <ErrorBox message={error} />
      <div className="row">
        <button className="btn primary" onClick={save}>저장</button>
        {saved && <span className="small" style={{ color: 'var(--ok)' }}>저장했습니다. 예시는 저장한 문구로 바뀌었습니다.</span>}
      </div>
    </div>
  )
}

function AppSection({ info }: { info: AppInfo }) {
  const [done, setDone] = useState(false)
  return (
    <div className="card">
      <h3>프로그램</h3>
      <div className="small">입금콕 {info.version}</div>
      <div className="small muted">데이터 폴더: {info.dataDir}</div>
      {done ? <div className="success-box mt">{T.shutdownDone}</div> : (
        <button className="btn mt" onClick={async () => {
          if (!confirm(T.shutdownConfirm)) return
          await api.post('/api/app/shutdown').catch(() => undefined)
          setDone(true)
        }}>입금콕 끄기</button>
      )}
    </div>
  )
}
