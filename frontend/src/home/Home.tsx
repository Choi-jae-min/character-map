import { useEffect, useRef, useState } from 'react'
import { api } from '../api'
import { FEATURES } from '../features'
import { useTheme } from '../theme'
import type { HomeData, WorkSummary } from '../types'
import { BrowseWorks } from './BrowseWorks'
import { FreshSnapshots, type FreshSnapshot } from './FreshSnapshots'
import { HeroBanner } from './HeroBanner'
import { HomeSide } from './HomeSide'
import { MyMaps } from './MyMaps'
import { PopularMaps, type PopularMap } from './PopularMaps'
import { RankedWorks, rankWorks } from './RankedWorks'
import { WorkSearch } from './WorkSearch'
import { Link } from '../router'
import { Invites } from './Invites'
import { JoinedMaps } from './JoinedMaps'
import { loginPath, useSession } from '../account/session'
import { AccountButton } from '../account/AccountButton'
import { MoonIcon, SunIcon } from '../components/icons'
import './home.css'
import './stage.css'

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

  const ranked = rankWorks(works)
  const themeLabel = mode === 'dark' ? '밝은 모드로 바꾸기' : '어두운 모드로 바꾸기'

  return (
    <div className="home stage">
      <HomeSide recent={home?.maps ?? []} joined={!!home?.joined.length} ranked={ranked.length > 0} />
      <main>
        <div className="stage-top">
          <WorkSearch works={works ?? []} inputRef={searchRef} />
          <div className="head-actions">
            <button type="button" className="square" onClick={toggleTheme} aria-label={themeLabel} title={themeLabel}>
              {mode === 'dark' ? <SunIcon /> : <MoonIcon />}
            </button>
            <AccountButton />
          </div>
        </div>
        {error && (
          <p className="warn" role="alert">
            서버에 연결하지 못했어요. backend가 켜져 있는지 확인해 주세요.
          </p>
        )}
        <HeroBanner onStart={startNew} />
        {user && home && <Invites items={home.invites} onChange={loadHome} />}
        {ready && !user ? (
          <section id="mine" className="home-sec login-prompt">
            <div>
              <h2>로그인하고 내 관계도 만들기</h2>
              <p className="mute">작품 찾기와 작품 페이지는 로그인하지 않아도 볼 수 있어요.</p>
            </div>
            <Link to={loginPath('/')} className="primary">
              로그인
            </Link>
          </section>
        ) : (
          <MyMaps data={home} mode={mode} onNew={user?.admin ? undefined : startNew} />
        )}
        {user && home && <JoinedMaps items={home.joined} />}
        <RankedWorks items={ranked} />
        {FEATURES.popularMaps && <PopularMaps items={POPULAR} mode={mode} />}
        {FEATURES.freshSnapshots && <FreshSnapshots items={FRESH} />}
        <BrowseWorks works={works} error={error} />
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
      </main>
    </div>
  )
}
