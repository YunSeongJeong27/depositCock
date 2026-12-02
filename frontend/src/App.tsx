import { useCallback, useEffect, useState } from 'react'
import { Link, NavLink, Route, Routes, useLocation } from 'react-router-dom'
import { api } from './api'
import { Brand } from './components/Ui'
import { commonText } from './texts/common'
import type { AppSettings } from './types'
import GroupBuyList from './pages/GroupBuyList'
import GroupBuyNew from './pages/GroupBuyNew'
import GroupBuyEdit from './pages/GroupBuyEdit'
import GroupBuyDetail from './pages/gb/GroupBuyDetail'
import SettingsPage from './pages/SettingsPage'

/** 입금콕 v2: 판매자 PC 에서 혼자 쓰는 화면. 로그인 없음 (docs/v2/design.md 13-2) */
export default function App() {
  const path = useLocation().pathname
  const [bandConnected, setBandConnected] = useState<boolean | null>(null)
  const refreshConnection = useCallback(() => {
    api.get<AppSettings>('/api/settings').then((s) => setBandConnected(s.bandConnected)).catch(() => setBandConnected(null))
  }, [])
  useEffect(refreshConnection, [refreshConnection, path])
  // 공구 상세(주문 표)는 PC 에서 더 넓게
  const wider = /^\/group-buys\/\d+$/.test(path)
  return (
    <div>
      <header className={`topbar${wider ? ' wider' : ''}`}>
        <Link to="/" className="brand"><Brand /></Link>
        <nav>
          <NavLink to="/" end>공구</NavLink>
          <NavLink to="/settings">설정</NavLink>
        </nav>
      </header>
      {bandConnected === false && !path.startsWith('/settings') && (
        <div className="banner warn">{commonText.bandNotConnected} <Link to="/settings">설정으로 가기</Link></div>
      )}
      <main className={`container wide${wider ? ' wider' : ''}`}>
        <Routes>
          <Route path="/" element={<GroupBuyList />} />
          <Route path="/group-buys" element={<GroupBuyList />} />
          <Route path="/group-buys/new" element={<GroupBuyNew />} />
          <Route path="/group-buys/:id/edit" element={<GroupBuyEdit />} />
          <Route path="/group-buys/:id" element={<GroupBuyDetail />} />
          <Route path="/settings" element={<SettingsPage onChanged={refreshConnection} />} />
          <Route path="*" element={<h2>화면을 찾을 수 없습니다.</h2>} />
        </Routes>
      </main>
      <footer className="footer">입금콕 · 이 PC 안에서만 열리는 화면입니다</footer>
    </div>
  )
}
