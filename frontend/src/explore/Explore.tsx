import type React from 'react'
import { useTheme } from '../theme'
import { colorOf, type Mode } from '../palette'
import { MoonIcon, SunIcon } from '../components/icons'
import { MiniMap } from './MiniMap'
import { COLLECTIONS, IMG, KEYWORDS, NOVELS, POPULAR, UPDATES, WEBTOONS, type Book, type Slot } from './sample'
import './explore.css'

const MAP_PATH = '/map'
const tint = (c: Slot, mode: Mode) => ({ '--c': colorOf(c, mode) }) as React.CSSProperties
const n = (v: number) => v.toLocaleString('ko-KR')

function BookShelf({ title, books, mode }: { title: string; books: Book[]; mode: Mode }) {
  return (
    <section className="x-box" aria-labelledby={`h-${title}`}>
      <div className="x-sh">
        <h2 id={`h-${title}`}>{title}</h2>
        <a href="#">더보기</a>
      </div>
      <ol className="x-covers">
        {books.map((b, i) => (
          <li key={b.title} style={tint(b.color, mode)}>
            <a href="#" className="x-cover">
              <span className="x-rank sm">{i + 1}</span>
              <img src={b.img} alt="" />
              <span className="x-ct">{b.title}</span>
            </a>
            <b>{b.title}</b>
            <small>관계도 {b.maps}개</small>
          </li>
        ))}
      </ol>
    </section>
  )
}

export default function Explore() {
  const [mode, toggleTheme] = useTheme()
  const themeLabel = mode === 'dark' ? '밝은 모드로 바꾸기' : '어두운 모드로 바꾸기'
  return (
    <div className="explore">
      <header className="x-top">
        <div className="x-wrap x-row">
          <a className="x-logo" href="/">
            Castmap
          </a>
          <nav aria-label="주 메뉴">
            <a className="on" href="/works" aria-current="page">
              둘러보기
            </a>
            <a href="#">소설</a>
            <a href="#">웹툰</a>
            <a href={MAP_PATH}>내 관계도</a>
          </nav>
          <label className="x-search">
            <span className="vh">검색</span>
            <input placeholder="작품, 인물, 관계 검색" />
            <svg viewBox="0 0 24 24" width="18" aria-hidden="true">
              <circle cx="11" cy="11" r="7" fill="none" stroke="currentColor" strokeWidth="2" />
              <path d="M16 16l5 5" stroke="currentColor" strokeWidth="2" />
            </svg>
          </label>
          <button type="button" className="x-btn x-square" onClick={toggleTheme} aria-label={themeLabel} title={themeLabel}>
            {mode === 'dark' ? <SunIcon /> : <MoonIcon />}
          </button>
          <a className="x-btn primary" href={MAP_PATH}>
            관계도 만들기
          </a>
        </div>
      </header>

      <main>
        <section className="x-hero">
          <div className="x-wrap x-hero-in">
            <div>
              <span className="x-chip">소설 · 웹툰</span>
              <h1>
                좋아하는 작품의
                <br />
                관계도를 만들고, 찾고, 나눠요
              </h1>
              <p>복잡한 인물 관계를 한 장으로. 직접 만들고, 다른 독자의 관계도도 둘러보세요.</p>
              <div className="x-cta">
                <a className="x-btn primary big" href={MAP_PATH}>
                  관계도 만들기
                </a>
                <a className="x-btn big" href="#popular">
                  관계도 둘러보기
                </a>
              </div>
            </div>
            <div className="x-hero-map" aria-hidden="true">
              <MiniMap
                mode={mode}
                label="예시"
                mini={{ faces: [IMG.seoha, IMG.kael, IMG.marsen, IMG.doyun, IMG.lea], rels: [[1, 0, 'pink'], [2, 0, 'red'], [3, 2, 'purple'], [4, 3, 'pink', true], [4, 2, null]] }}
              />
              <div className="x-tags">
                {(['짝사랑:pink', '원수:red', '배신:purple'] as const).map((t) => {
                  const [l, c] = t.split(':') as [string, Slot]
                  return (
                    <span key={l} className="x-pill" style={tint(c, mode)}>
                      {l}
                    </span>
                  )
                })}
              </div>
            </div>
          </div>
        </section>

        <p className="x-wrap x-sample">지금은 예시 작품과 숫자로 보여줘요. 공유 기능이 생기면 실제 관계도로 바뀌어요.</p>

        <div className="x-wrap x-keys">
          <b>많이 찾는 관계</b>
          {KEYWORDS.map((k) => (
            <a key={k} className="x-key" href="#">
              #{k}
            </a>
          ))}
        </div>

        <section className="x-wrap x-sec" id="popular" aria-labelledby="h-popular">
          <div className="x-sh">
            <h2 id="h-popular">인기 관계도</h2>
            <span>지금 많이 보고 저장한 관계도예요</span>
            <a href="#">더보기</a>
          </div>
          <ol className="x-pop">
            {POPULAR.map((p, i) => (
              <li key={p.title} className="x-pc">
                <a href="#">
                  <div className="x-pm">
                    <span className="x-rank">{i + 1}</span>
                    <MiniMap mini={p.mini} mode={mode} label={p.title} />
                  </div>
                  <h3>{p.title}</h3>
                  <p className="x-meta">
                    {p.kind} · 관계도 {p.maps}개
                  </p>
                  <div className="x-stats">
                    <span>저장 {n(p.saves)}</span>
                    <span>좋아요 {n(p.likes)}</span>
                    {p.badge && <em>{p.badge}</em>}
                  </div>
                </a>
              </li>
            ))}
          </ol>
        </section>

        <div className="x-wrap x-two">
          <BookShelf title="인기 소설" books={NOVELS} mode={mode} />
          <BookShelf title="인기 웹툰" books={WEBTOONS} mode={mode} />
        </div>

        <div className="x-wrap x-two">
          <section className="x-box" aria-labelledby="h-updates">
            <div className="x-sh">
              <h2 id="h-updates">최근 업데이트</h2>
              <a href="#">더보기</a>
            </div>
            <ul className="x-ups">
              {UPDATES.map((u) => (
                <li key={u.title}>
                  <img src={u.img} alt="" />
                  <b>{u.title}</b>
                  <span className="x-tag" style={tint(u.color, mode)}>
                    {u.tag}
                  </span>
                  <span className="x-d">{u.desc}</span>
                  <time>{u.when}</time>
                </li>
              ))}
            </ul>
          </section>
          <section className="x-box" aria-labelledby="h-cols">
            <div className="x-sh">
              <h2 id="h-cols">추천 모음</h2>
              <a href="#">더보기</a>
            </div>
            <div className="x-cols">
              {COLLECTIONS.map((c) => (
                <a key={c.title} className="x-col" href="#" style={tint(c.color, mode)}>
                  <img src={c.img} alt="" />
                  <h3>{c.title}</h3>
                  <p>{c.desc}</p>
                  <small>관계도 {c.maps}개</small>
                </a>
              ))}
            </div>
          </section>
        </div>
      </main>

      <footer className="x-foot">
        <div className="x-wrap x-row">
          <span className="x-logo sm">Castmap</span>
          <span>소설·웹툰 속 인물 관계를 한 장으로</span>
          <nav aria-label="바닥 메뉴">
            <a href="/">서비스 소개</a>
            <a href="#">이용약관</a>
            <a href="#">개인정보처리방침</a>
          </nav>
        </div>
      </footer>
    </div>
  )
}
