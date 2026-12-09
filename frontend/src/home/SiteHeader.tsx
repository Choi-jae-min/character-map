import type { Mode } from '../palette'
import { Link } from '../router'
import { MoonIcon, SunIcon } from '../components/icons'
import { AccountButton } from '../account/AccountButton'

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
        {/* 홈에서는 같은 쪽 안에서 건너뛰고, 다른 화면에서는 홈을 새로 연다 */}
        <a href="/#mine">내 관계도</a>
        <a href="/#browse">작품 둘러보기</a>
      </nav>
      <div className="head-actions">
        <button type="button" className="square" onClick={onToggleTheme} aria-label={themeLabel} title={themeLabel}>
          {mode === 'dark' ? <SunIcon /> : <MoonIcon />}
        </button>
        <AccountButton />
      </div>
    </header>
  )
}
