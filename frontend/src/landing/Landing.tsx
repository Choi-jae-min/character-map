import { useState } from 'react'
import { useTheme } from '../theme'
import { MoonIcon, SunIcon } from '../components/icons'
import { DemoMap } from './DemoMap'
import { STOPS } from './story'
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

        <section className="l-feats">
          <div>
            <h2>적는 대로 그려져요</h2>
            <p>"카엘 → 이서하 : 짝사랑"처럼 한 줄씩 적으면 인물 카드와 선이 알아서 자리를 잡아요.</p>
          </div>
          <div>
            <h2>중요한 관계만 색으로</h2>
            <p>별표를 친 관계만 색을 입히고 나머지는 회색으로 둬서, 인물이 많아도 큰 줄기가 먼저 보여요.</p>
          </div>
          <div>
            <h2>시점마다 따로 남겨요</h2>
            <p>새 시점은 앞 시점을 복사해서 시작해요. 바뀐 관계만 고치면 이전 시점의 관계도는 그대로 남아요.</p>
          </div>
          <div>
            <h2>이미지로 저장해 공유</h2>
            <p>작품 이름과 시점이 적힌 이미지로 저장해서 리뷰나 커뮤니티 글에 붙일 수 있어요.</p>
          </div>
        </section>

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
