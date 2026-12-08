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
import './home.css'

// 공유·복사·공개 범위가 생기면 서버에서 받는다 (개발 순서 2단계). 그 전에는 비어 있어서 섹션이 그려지지 않는다.
const POPULAR: PopularMap[] = []
const FRESH: FreshSnapshot[] = []

/** 홈 화면 (정책 11장, 디자인 규칙 14장). 로그인된 상태로 가정한다 (정책 12장). */
export function Home() {
  const [mode, toggleTheme] = useTheme()
  const [home, setHome] = useState<HomeData | null>(null)
  const [works, setWorks] = useState<WorkSummary[] | null>(null)
  const [error, setError] = useState(false)
  const searchRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    api.home().then(setHome, () => setError(true))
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
        <MyMaps data={home} mode={mode} onNew={startNew} />
        {FEATURES.popularMaps && <PopularMaps items={POPULAR} mode={mode} />}
      </main>
      {FEATURES.freshSnapshots && <FreshSnapshots items={FRESH} />}
      <div className="home-main">
        <BrowseWorks works={works} error={error} />
      </div>
      <footer className="site-foot">
        <div>
          <b>등장인물 관계도</b>
          {/* 아직 페이지가 없어서 링크 자리만 둔다 (정책 9장) */}
          <a href="#" onClick={(e) => e.preventDefault()} title="준비 중">
            이용약관
          </a>
          <a href="#" onClick={(e) => e.preventDefault()} title="준비 중">
            개인정보처리방침
          </a>
          <a href="#" onClick={(e) => e.preventDefault()} title="준비 중">
            신고하기
          </a>
        </div>
      </footer>
    </div>
  )
}
