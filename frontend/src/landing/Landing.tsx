import { useState } from 'react'
import { useTheme } from '../theme'
import { MoonIcon, SunIcon } from '../components/icons'
import { DemoMap } from './DemoMap'
import { STOPS } from './story'
import { Features } from './Features'
import './landing.css'

/** 관계도 화면 주소. 메인(작품 목록) 페이지가 생기면 그쪽으로 바꾼다. */
export const MAP_PATH = '/map'

export default function Landing() {
  const [mode, toggleTheme] = useTheme()
  const [at, setAt] = useState(1)
  const stop = STOPS[at]
  const themeLabel = mode === 'dark' ? '밝은 모드로 바꾸기' : '어두운 모드로 바꾸기'

  return (
    <div className="landing">
      <header className="l-head">
        <a className="l-logo" href="/">
          Castmap
        </a>
        <nav>
          <button type="button" className="l-btn l-square" onClick={toggleTheme} aria-label={themeLabel} title={themeLabel}>
            {mode === 'dark' ? <SunIcon /> : <MoonIcon />}
          </button>
          <a className="l-btn" href={MAP_PATH}>
            내 관계도 열기
          </a>
        </nav>
      </header>

      <main>
        <section className="l-hero">
          <div className="l-copy">
            <h1>읽던 소설의 인물 관계를 한 장으로</h1>
            <p className="l-lead">
              인물과 관계를 한 줄씩 적으면 관계도가 그려져요. 회차가 지나 관계가 바뀌면 시점을 나눠 따로 남길 수 있어요.
            </p>
            <div className="l-cta">
              <a className="l-btn primary" href={MAP_PATH}>
                관계도 만들기
              </a>
            </div>
          </div>

          <div className="l-demo">
            <div className="l-stage">
              <DemoMap key={stop.id} id="hero" mode={mode} w={860} h={520} people={stop.people} rels={stop.rels} />
              <span className="l-pill">
                {stop.name} 기준 · {stop.ep}
              </span>
            </div>
            <div className="l-timeline" role="group" aria-label="시점 고르기">
              <div className="l-track" aria-hidden="true">
                <div className="l-fill" style={{ width: `${(at / (STOPS.length - 1)) * 100}%` }} />
              </div>
              {STOPS.map((s, i) => (
                <button
                  key={s.id}
                  type="button"
                  className={`l-stop${i === at ? ' on' : ''}${i < at ? ' done' : ''}`}
                  aria-pressed={i === at}
                  onClick={() => setAt(i)}
                >
                  <i aria-hidden="true" />
                  <span>
                    {s.name} <small>{s.ep}</small>
                  </span>
                </button>
              ))}
            </div>
            <p className="l-note" aria-live="polite">
              {stop.note}
            </p>
          </div>
        </section>

        <Features mode={mode} />

        <section className="l-end">
          <h2>지금 읽는 작품부터 정리해 보세요</h2>
          <a className="l-btn primary" href={MAP_PATH}>
            관계도 만들기
          </a>
        </section>
      </main>

      <footer className="l-foot">Castmap · 예시 인물과 관계는 지어낸 것이에요</footer>
    </div>
  )
}
