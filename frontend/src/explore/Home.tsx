import type { Mode } from '../palette'
import { MiniMap } from './MiniMap'
import { MyMaps } from './MyMaps'
import { Cover, n, tint } from './parts'
import { listHref, onNav, workHref } from './route'
import { bySlug, COLLECTIONS, IMG, KEYWORDS, miniOf, POPULAR_MAPS, ranked, WORKS, UPDATES, type Kind, type Slot } from './sample'

const BADGES = ['실시간 1위', '급상승', '인기 유지']

function BookShelf({ kind, mode }: { kind: Kind; mode: Mode }) {
  const books = ranked(WORKS.filter((w) => w.kind === kind)).slice(0, 5)
  const title = `인기 ${kind}`
  return (
    <section className="x-box" aria-labelledby={`h-${kind}`}>
      <div className="x-sh">
        <h2 id={`h-${kind}`}>{title}</h2>
        <a href={listHref(kind)} onClick={onNav}>
          더보기
        </a>
      </div>
      <ol className="x-covers">
        {books.map((b, i) => (
          <li key={b.slug}>
            <Cover w={b} rank={i + 1} mode={mode} />
            <b>{b.title}</b>
            <small>관계도 {b.maps.length}개</small>
          </li>
        ))}
      </ol>
    </section>
  )
}

export function Home({ mode }: { mode: Mode }) {
  const hero = WORKS[0]
  return (
    <>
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
              <a className="x-btn primary big" href="/map">
                관계도 만들기
              </a>
              <a className="x-btn big" href="#popular">
                관계도 둘러보기
              </a>
            </div>
          </div>
          <a className="x-hero-map" href={workHref(hero.slug, hero.maps[1].id)} onClick={onNav} aria-label={`${hero.title} 예시 관계도 보기`}>
            <MiniMap mode={mode} label="예시" mini={{ faces: [IMG.seoha, IMG.kael, IMG.marsen, IMG.doyun, IMG.lea], rels: [[1, 0, 'pink'], [2, 0, 'red'], [3, 2, 'purple'], [4, 3, 'pink', true], [4, 2, null]] }} />
            <div className="x-tags" aria-hidden="true">
              {(['짝사랑:pink', '원수:red', '배신:purple'] as const).map((t) => {
                const [l, c] = t.split(':') as [string, Slot]
                return (
                  <span key={l} className="x-pill" style={tint(c, mode)}>
                    {l}
                  </span>
                )
              })}
            </div>
          </a>
        </div>
      </section>

      <p className="x-wrap x-sample">다른 독자의 관계도는 지금 예시 작품과 숫자로 보여줘요. 공유 기능이 생기면 실제 관계도로 바뀌어요.</p>

      <div className="x-wrap x-keys">
        <b>많이 찾는 관계</b>
        {KEYWORDS.map((k) => (
          <a key={k} className="x-key" href={listHref(null, k)} onClick={onNav}>
            #{k}
          </a>
        ))}
      </div>

      <MyMaps />

      <section className="x-wrap x-sec" id="popular" aria-labelledby="h-popular">
        <div className="x-sh">
          <h2 id="h-popular">인기 관계도</h2>
          <span>지금 많이 보고 저장한 관계도예요</span>
          <a href={listHref(null)} onClick={onNav}>
            더보기
          </a>
        </div>
        <ol className="x-pop">
          {POPULAR_MAPS.slice(0, 4).map(({ work, map }, i) => (
            <li key={map.id} className="x-pc">
              <a href={workHref(work.slug, map.id)} onClick={onNav}>
                <div className="x-pm">
                  <span className="x-rank">{i + 1}</span>
                  <MiniMap mini={miniOf(work, map)} mode={mode} label={work.title} />
                </div>
                <h3>{work.title}</h3>
                <p className="x-meta">
                  {work.kind} · {map.point}
                </p>
                <div className="x-stats">
                  <span>저장 {n(map.saves)}</span>
                  <span>좋아요 {n(map.likes)}</span>
                  {BADGES[i] && <em>{BADGES[i]}</em>}
                </div>
              </a>
            </li>
          ))}
        </ol>
      </section>

      <div className="x-wrap x-two">
        <BookShelf kind="소설" mode={mode} />
        <BookShelf kind="웹툰" mode={mode} />
      </div>

      <div className="x-wrap x-two">
        <section className="x-box" aria-labelledby="h-updates">
          <div className="x-sh">
            <h2 id="h-updates">최근 업데이트</h2>
          </div>
          <ul className="x-ups">
            {UPDATES.map((u) => {
              const w = bySlug(u.slug)!
              return (
                <li key={u.slug}>
                  <a href={workHref(w.slug)} onClick={onNav}>
                    <img src={w.img} alt="" />
                    <b>{w.title}</b>
                    <span className="x-tag" style={tint(u.color, mode)}>
                      {u.tag}
                    </span>
                    <span className="x-d">{u.desc}</span>
                    <time>{u.when}</time>
                  </a>
                </li>
              )
            })}
          </ul>
        </section>
        <section className="x-box" aria-labelledby="h-cols">
          <div className="x-sh">
            <h2 id="h-cols">추천 모음</h2>
          </div>
          <div className="x-cols">
            {COLLECTIONS.map((c) => {
              const maps = WORKS.filter((w) => w.tags.includes(c.q)).reduce((s, w) => s + w.maps.length, 0)
              return (
                <a key={c.title} className="x-col" href={listHref(null, c.q)} onClick={onNav} style={tint(c.color, mode)}>
                  <img src={c.img} alt="" />
                  <h3>{c.title}</h3>
                  <p>{c.desc}</p>
                  <small>관계도 {maps}개</small>
                </a>
              )
            })}
          </div>
        </section>
      </div>
    </>
  )
}
