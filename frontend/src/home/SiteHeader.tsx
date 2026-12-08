import type { Mode } from '../palette'
import { Link } from '../router'
import { MoonIcon, SunIcon } from '../components/icons'

/** 홈 머리줄: 앱 제목, 주 메뉴(내 관계도 / 작품 둘러보기), 해/달, 계정. */
export function SiteHeader({ mode, onToggleTheme }: { mode: Mode; onToggleTheme: () => void }) {
  const themeLabel = mode === 'dark' ? '밝은 모드로 바꾸기' : '어두운 모드로 바꾸기'
  return (
    <header className="site-head">
      <h1>
        <Link to="/" className="home-link">
          등장인물 관계도
        </Link>
      </h1>
      <nav aria-label="주 메뉴" className="site-nav">
        <a href="#mine" aria-current="page">
          내 관계도
        </a>
        <a href="#browse">작품 둘러보기</a>
      </nav>
      <div className="head-actions">
        <button type="button" className="square" onClick={onToggleTheme} aria-label={themeLabel} title={themeLabel}>
          {mode === 'dark' ? <SunIcon /> : <MoonIcon />}
        </button>
        {/* 로그인은 마지막 단계에 붙인다 (정책 12장). 지금은 로그인된 상태로 보고 자리만 둔다. */}
        <button type="button" className="square account" aria-label="내 계정 (준비 중)" title="내 계정 (준비 중)">
          나
        </button>
      </div>
    </header>
  )
}
