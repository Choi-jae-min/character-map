import { useEffect, useRef, useState } from 'react'
import { api } from '../api'
import { FEATURES } from '../features'
import { useTheme } from '../theme'
import type { HomeData, WorkSummary } from '../types'
import { BrowseWorks } from './BrowseWorks'
import { FreshSnapshots, type FreshSnapshot } from './FreshSnapshots'
import { HeroMap } from './HeroMap'
import { MyMaps } from './MyMaps'
import { PopularMaps, type PopularMap } from './PopularMaps'
import { Ribbon } from './Ribbon'
import { SiteHeader } from './SiteHeader'
import { TypedLine } from './TypedLine'
import { WorkSearch } from './WorkSearch'
import { Link } from '../router'
import { Invites } from './Invites'
import { JoinedMaps } from './JoinedMaps'
import { loginPath, useSession } from '../account/session'
import './home.css'

// 공유·복사·공개 범위가 생기면 서버에서 받는다 (개발 순서 2단계). 그 전에는 비어 있어서 섹션이 그려지지 않는다.
const POPULAR: PopularMap[] = []
const FRESH: FreshSnapshot[] = []

/** 홈 화면 (정책 11장, 디자인 규칙 14장). 비회원에게는 내 관계도 대신 로그인 안내를 보여 준다. */
export function Home() {
  const [mode, toggleTheme] = useTheme()
  const { ready, user } = useSession()
  const [home, setHome] = useState<HomeData | null>(null)
  const [works, setWorks] = useState<WorkSummary[] | null>(null)
  const [error, setError] = useState(false)
  const searchRef = useRef<HTMLInputElement>(null)

  const loadHome = () => api.home().then(setHome, () => setError(true))
  useEffect(() => {
    if (ready) loadHome()
  }, [ready, user])
  useEffect(() => {
    api.works().then(setWorks, () => setError(true))
  }, [])

  const startNew = () => {
    window.scrollTo({ top: 0, behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' })
    searchRef.current?.focus({ preventScroll: true })
  }

  return (
    <div className="home">
      <SiteHeader mode={mode} onToggleTheme={toggleTheme} />
      <section aria-labelledby="hero-title" className="hero grid-bg">
        <div className="hero-inner">
          <div className="hero-text">
            <h2 id="hero-title">
              어떤 작품의
              <br />
              관계도를 그릴까요?
            </h2>
            <TypedLine />
            <p className="hero-sub">한 줄씩 적으면 관계도가 그려져요. 먼저 작품을 찾아 주세요.</p>
            <WorkSearch works={works ?? []} inputRef={searchRef} />
            {error && (
              <p className="warn" role="alert">
                서버에 연결하지 못했어요. backend가 켜져 있는지 확인해 주세요.
              </p>
            )}
          </div>
          <HeroMap mode={mode} />
        </div>
      </section>
      <Ribbon />
      <main className="home-main">
        {user && home && <Invites items={home.invites} onChange={loadHome} />}
        {ready && !user ? (
          <section id="mine" className="home-sec login-prompt">
            <h2>로그인하고 내 관계도 만들기</h2>
            <p className="mute">작품 찾기와 작품 페이지는 로그인하지 않아도 볼 수 있어요.</p>
            <div className="auth-links">
              <Link to={loginPath('/')} className="primary">
                로그인
              </Link>
              <Link to="/signup">가입하기</Link>
            </div>
          </section>
        ) : (
          <MyMaps data={home} mode={mode} onNew={startNew} />
        )}
        {user && home && <JoinedMaps items={home.joined} />}
        {FEATURES.popularMaps && <PopularMaps items={POPULAR} mode={mode} />}
      </main>
      {FEATURES.freshSnapshots && <FreshSnapshots items={FRESH} />}
      <div className="home-main">
        <BrowseWorks works={works} error={error} />
      </div>
      <footer className="site-foot">
        <div>
          <b>등장인물 관계도</b>
          <Link to="/terms">이용약관 (초안)</Link>
          <Link to="/privacy">개인정보처리방침 (초안)</Link>
          {/* 신고 화면은 나중에 만든다 (정책 9장, 16장) */}
          <a href="#" onClick={(e) => e.preventDefault()} title="준비 중">
            신고하기
          </a>
        </div>
      </footer>
    </div>
  )
}
