import type React from 'react'
import { useEffect, useRef } from 'react'
import { colorOf, PLAIN, type Mode } from '../palette'
import { MiniMap } from './MiniMap'
import { Cover, n, NewWork, tint } from './parts'
import { go, listHref, onNav, workHref } from './route'
import { bySlug, likesOf, miniOf, savesOf, type SampleMap, type SampleWork } from './sample'

/** 관계도 한 장 미리보기 창. 닫으면 주소에서 ?map= 을 뺀다. */
function MapPreview({ w, m, mode }: { w: SampleWork; m: SampleMap; mode: Mode }) {
  const ref = useRef<HTMLDialogElement>(null)
  useEffect(() => {
    const d = ref.current!
    if (!d.open) d.showModal()
  }, [])
  const close = () => go(workHref(w.slug), true)
  return (
    <dialog ref={ref} className="x-dlg" onClose={close} onClick={(e) => e.target === ref.current && ref.current.close()} aria-labelledby="h-dlg">
      <div className="x-dlg-in">
        <div className="x-sh">
          <h2 id="h-dlg">{m.point}</h2>
          <span>{m.author} 님의 관계도</span>
          <button type="button" className="x-btn x-square" onClick={() => ref.current!.close()} aria-label="닫기">
            ✕
          </button>
        </div>
        <div className="x-pm">
          <MiniMap mini={miniOf(w, m)} mode={mode} label={`${w.title} ${m.point}`} big />
        </div>
        <ul className="x-rels">
          {m.rels.map(([a, b, label, c, dash], i) => (
            <li key={i} className={dash ? 'ended' : undefined}>
              <b>{w.people[a].name}</b>
              <span className="x-arrow" aria-label="에서">→</span>
              <b>{w.people[b].name}</b>
              <span className="x-tag" style={{ '--c': c ? colorOf(c, mode) : PLAIN[mode] } as React.CSSProperties}>
                {label}
                {dash && ' (끝남)'}
              </span>
            </li>
          ))}
        </ul>
        <div className="x-stats">
          <span>저장 {n(m.saves)}</span>
          <span>좋아요 {n(m.likes)}</span>
        </div>
        <p className="x-sample">예시 관계도예요. 다른 독자의 관계도를 저장하는 기능은 공유 기능과 함께 생겨요.</p>
      </div>
    </dialog>
  )
}

export function WorkPage({ slug, mapId, mode }: { slug: string; mapId: string | null; mode: Mode }) {
  const w = bySlug(slug)
  useEffect(() => {
    document.title = w ? `${w.title} 관계도 · Castmap` : 'Castmap'
    return () => {
      document.title = 'Castmap · 웹소설 등장인물 관계도'
    }
  }, [w])
  if (!w)
    return (
      <section className="x-wrap x-sec x-empty">
        <p>찾는 작품이 없어요.</p>
        <a className="x-btn" href="/works" onClick={onNav}>
          둘러보기로 가기
        </a>
      </section>
    )
  const open = w.maps.find((m) => m.id === mapId)
  return (
    <>
      <nav className="x-wrap x-crumb" aria-label="위치">
        <a href="/works" onClick={onNav}>
          둘러보기
        </a>
        <span aria-hidden="true">/</span>
        <a href={listHref(w.kind)} onClick={onNav}>
          {w.kind}
        </a>
      </nav>

      <section className="x-wrap x-work" aria-labelledby="h-work" style={tint(w.color, mode)}>
        <Cover w={w} mode={mode} big />
        <div>
          <span className="x-chip">{w.kind}</span>
          <h1 id="h-work">{w.title}</h1>
          <p>{w.summary}</p>
          <div className="x-wtags">
            {w.tags.map((t) => (
              <a key={t} href={listHref(null, t)} onClick={onNav}>
                #{t}
              </a>
            ))}
          </div>
          <div className="x-stats">
            <span>관계도 {w.maps.length}개</span>
            <span>저장 {n(savesOf(w))}</span>
            <span>좋아요 {n(likesOf(w))}</span>
          </div>
          <div className="x-cta">
            <NewWork initial={w.title} label="이 작품으로 내 관계도 만들기" className="x-btn primary big" />
          </div>
        </div>
      </section>

      <section className="x-wrap x-sec" aria-labelledby="h-people">
        <div className="x-sh">
          <h2 id="h-people">등장인물</h2>
          <span>{w.people.length}명</span>
        </div>
        <ul className="x-people">
          {w.people.map((p) => (
            <li key={p.name}>
              <img src={p.img} alt="" />
              <b>{p.name}</b>
            </li>
          ))}
        </ul>
      </section>

      <section className="x-wrap x-sec" aria-labelledby="h-maps">
        <div className="x-sh">
          <h2 id="h-maps">독자들이 만든 관계도</h2>
          <span>시점별로 골라 보세요</span>
        </div>
        <ol className="x-pop">
          {w.maps.map((m) => (
            <li key={m.id} className="x-pc">
              <a href={workHref(w.slug, m.id)} onClick={onNav}>
                <div className="x-pm">
                  <MiniMap mini={miniOf(w, m)} mode={mode} label={`${w.title} ${m.point}`} />
                </div>
                <h3>{m.point}</h3>
                <p className="x-meta">
                  {m.author} · 관계 {m.rels.length}개
                </p>
                <div className="x-stats">
                  <span>저장 {n(m.saves)}</span>
                  <span>좋아요 {n(m.likes)}</span>
                </div>
              </a>
            </li>
          ))}
        </ol>
      </section>

      {open && <MapPreview key={open.id} w={w} m={open} mode={mode} />}
    </>
  )
}
