import { useState } from 'react'
import { useTheme } from '../theme'
import { MoonIcon, SunIcon } from '../components/icons'
import { colorOf } from '../palette'
import { DemoMap } from './DemoMap'
import { STOPS } from './story'
import { Features } from './Features'
import { Portrait } from './Portrait'
import './landing.css'

/** 관계도 화면 주소. 메인(작품 목록) 페이지가 생기면 그쪽으로 바꾼다. */
export const MAP_PATH = '/map'

// 첫 화면 콜라주: 인물 사진 카드와 관계 이름표 스티커. 위치는 1240×700 기준.
const FACES = [
  { n: '카엘', badge: '기사', x: 10, y: 150, w: 156, r: -6 },
  { n: '이서하', badge: '주인공', x: 1074, y: 140, w: 156, r: 5 },
  { n: '레아', x: 190, y: 470, w: 132, r: 4 },
  { n: '마르센 공작', x: 900, y: 480, w: 132, r: -4 },
]
const STICKERS = [
  { l: '짝사랑', c: 'pink', x: 140, y: 60, r: -8 },
  { l: '가문의 원수', c: 'red', x: 900, y: 50, r: 6 },
  { l: '배신', c: 'purple', x: 60, y: 420, r: 5 },
  { l: '스승 · 끝남', c: 'teal', x: 1060, y: 440, r: -5 },
  { l: '계약 호위', c: 'blue', x: 560, y: 600, r: -2 },
]
// 스티커와 사진 카드를 잇는 관계선
const THREADS = [
  { d: 'M210 92 C 260 160, 140 150, 110 168', c: 'pink' },
  { d: 'M1000 82 C 1040 120, 1090 110, 1120 150', c: 'red' },
  { d: 'M112 460 C 140 520, 180 520, 205 520', c: 'purple', dash: true },
  { d: 'M1120 470 C 1080 530, 1060 520, 1030 530', c: 'teal' },
  { d: 'M330 560 C 430 660, 480 640, 560 625', c: 'blue' },
  { d: 'M900 560 C 800 650, 760 640, 700 625', c: 'blue' },
]

export default function Landing() {
  const [mode, toggleTheme] = useTheme()
  const [at, setAt] = useState(1)
  const stop = STOPS[at]
  const themeLabel = mode === 'dark' ? '밝은 모드로 바꾸기' : '어두운 모드로 바꾸기'

  return (
    <div className="landing">
      <div className="l-paper">
        <header className="l-head l-wrap">
          <a className="l-logo" href="/">
            Castmap
          </a>
          <nav>
            <button type="button" className="l-btn l-square" onClick={toggleTheme} aria-label={themeLabel} title={themeLabel}>
              {mode === 'dark' ? <SunIcon /> : <MoonIcon />}
            </button>
            <a className="l-btn" href="/works">
              둘러보기
            </a>
            <a className="l-btn" href={MAP_PATH}>
              내 관계도
            </a>
            <a className="l-btn primary" href={MAP_PATH}>
              관계도 만들기
            </a>
          </nav>
        </header>

        <section className="l-hero l-wrap">
          <div className="l-collage" aria-hidden="true">
            <svg className="l-threads" viewBox="0 0 1240 700">
              {THREADS.map((t, i) => (
                <path key={i} d={t.d} fill="none" stroke={colorOf(t.c, mode)} strokeWidth="3" strokeLinecap="round" strokeDasharray={t.dash ? '8 7' : undefined} />
              ))}
            </svg>
            {FACES.map((f) => (
              <figure key={f.n} className="l-face" style={{ left: f.x, top: f.y, width: f.w, transform: `rotate(${f.r}deg)` }}>
                <svg viewBox="0 0 100 100">
                  <Portrait name={f.n} x={0} y={0} size={100} round={14} />
                </svg>
                <figcaption>
                  {f.n}
                  {f.badge && <small>{f.badge}</small>}
                </figcaption>
              </figure>
            ))}
            {STICKERS.map((s) => (
              <span key={s.l} className="l-sticker" style={{ left: s.x, top: s.y, transform: `rotate(${s.r}deg)`, borderColor: colorOf(s.c, mode) }}>
                <i style={{ background: colorOf(s.c, mode) }} />
                {s.l}
              </span>
            ))}
          </div>
          <div className="l-copy">
            <h1>
              내가 읽는 소설,
              <br />
              관계도 한 장
            </h1>
            <p className="l-lead">인물과 관계를 한 줄씩 적으면 관계도가 그려져요. 회차가 지나 관계가 바뀌면 시점을 나눠 따로 남겨요.</p>
            <a className="l-btn primary l-big" href={MAP_PATH}>
              관계도 만들기
            </a>
          </div>
        </section>

        <section className="l-demo l-wrap" aria-label="예시 관계도">
          <div className="l-stage">
            <div className="l-bar">
              <b>몰락 영애의 서기관 일지</b>
              <div className="l-tabs" role="group" aria-label="시점 고르기">
                {STOPS.map((s, i) => (
                  <button key={s.id} type="button" className={i === at ? 'on' : ''} aria-pressed={i === at} onClick={() => setAt(i)}>
                    {s.name}
                    {i === at && ` · ${s.ep}`}
                  </button>
                ))}
              </div>
            </div>
            <div className="l-map">
              <DemoMap key={stop.id} id="hero" mode={mode} w={860} h={520} people={stop.people} rels={stop.rels} />
            </div>
            <p className="l-note" aria-live="polite">
              <b>{stop.name}</b> {stop.note}
            </p>
          </div>
        </section>
      </div>

      <div className="l-wrap">
        <Features mode={mode} />
      </div>

      <section className="l-end">
        <h2>지금 읽는 작품부터 정리해 보세요</h2>
        <a className="l-btn l-big" href={MAP_PATH}>
          관계도 만들기
        </a>
      </section>

      <footer className="l-foot l-wrap">Castmap · 예시 인물과 관계, 그림은 지어낸 것이에요</footer>
    </div>
  )
}
