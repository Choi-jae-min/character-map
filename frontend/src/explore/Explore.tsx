import { useEffect, useState, type FormEvent } from 'react'
import { useTheme } from '../theme'
import { MoonIcon, SunIcon } from '../components/icons'
import { Home } from './Home'
import { WorkList } from './WorkList'
import { WorkPage } from './WorkPage'
import { go, listHref, onNav, useRoute } from './route'
import './explore.css'

const MAP_PATH = '/map'

export default function Explore() {
  const [mode, toggleTheme] = useTheme()
  const route = useRoute()
  const routeQ = route.view === 'list' ? route.q : ''
  const [q, setQ] = useState(routeQ)
  useEffect(() => setQ(routeQ), [routeQ])
  const themeLabel = mode === 'dark' ? '밝은 모드로 바꾸기' : '어두운 모드로 바꾸기'
  const current = route.view === 'home' ? 'home' : route.view === 'list' && !route.q ? route.kind : null

  const submit = (e: FormEvent) => {
    e.preventDefault()
    const k = q.trim()
    go(k ? listHref(null, k) : '/works')
  }
  const navLink = (key: typeof current, href: string, label: string) => (
    <a href={href} onClick={onNav} className={[current === key && 'on', key !== 'home' && 'k'].filter(Boolean).join(' ') || undefined} aria-current={current === key ? 'page' : undefined}>
      {label}
    </a>
  )

  return (
    <div className="explore">
      <header className="x-top">
        <div className="x-wrap x-row">
          <a className="x-logo" href="/">
            Castmap
          </a>
          <nav aria-label="주 메뉴">
            {navLink('home', '/works', '둘러보기')}
            {navLink('소설', listHref('소설'), '소설')}
            {navLink('웹툰', listHref('웹툰'), '웹툰')}
            <a href={MAP_PATH}>내 관계도</a>
          </nav>
          <form className="x-search" role="search" onSubmit={submit}>
            <label className="vh" htmlFor="x-q">
              검색
            </label>
            <input id="x-q" type="search" value={q} onChange={(e) => setQ(e.target.value)} placeholder="작품, 인물, 관계 검색" />
            <button type="submit" aria-label="검색">
              <svg viewBox="0 0 24 24" width="18" aria-hidden="true">
                <circle cx="11" cy="11" r="7" fill="none" stroke="currentColor" strokeWidth="2" />
                <path d="M16 16l5 5" stroke="currentColor" strokeWidth="2" />
              </svg>
            </button>
          </form>
          <button type="button" className="x-btn x-square" onClick={toggleTheme} aria-label={themeLabel} title={themeLabel}>
            {mode === 'dark' ? <SunIcon /> : <MoonIcon />}
          </button>
          <a className="x-btn primary" href={MAP_PATH}>
            관계도 만들기
          </a>
        </div>
      </header>

      <main>
        {route.view === 'home' && <Home mode={mode} />}
        {route.view === 'list' && <WorkList kind={route.kind} q={route.q} mode={mode} />}
        {route.view === 'work' && <WorkPage slug={route.slug} mapId={route.map} mode={mode} />}
      </main>

      <footer className="x-foot">
        <div className="x-wrap x-row">
          <span className="x-logo sm">Castmap</span>
          <span>소설·웹툰 속 인물 관계를 한 장으로</span>
          <nav aria-label="바닥 메뉴">
            <a href="/">서비스 소개</a>
          </nav>
        </div>
      </footer>
    </div>
  )
}
