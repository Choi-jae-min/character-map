import type { Mode } from '../palette'
import { Cover, NewWork } from './parts'
import { listHref, onNav } from './route'
import { ranked, search, WORKS, type Kind } from './sample'

const TABS: [Kind | null, string][] = [
  [null, '전체'],
  ['소설', '소설'],
  ['웹툰', '웹툰'],
]

/** 소설·웹툰 목록과 검색 결과 */
export function WorkList({ kind, q, mode }: { kind: Kind | null; q: string; mode: Mode }) {
  const base = q ? search(q) : ranked(WORKS)
  const list = kind ? base.filter((w) => w.kind === kind) : base
  const heading = q ? `‘${q}’ 검색 결과` : kind ? `${kind} 관계도` : '전체 작품'
  return (
    <section className="x-wrap x-sec x-list" aria-labelledby="h-list">
      <div className="x-sh">
        <h1 id="h-list">{heading}</h1>
        <span>{list.length}개 작품</span>
      </div>
      <nav className="x-tabs" aria-label="작품 종류">
        {TABS.map(([k, label]) => (
          <a key={label} href={listHref(k, q)} onClick={onNav} className={k === kind ? 'on' : undefined} aria-current={k === kind ? 'page' : undefined}>
            {label}
          </a>
        ))}
      </nav>
      {list.length ? (
        <ol className="x-grid">
          {list.map((w) => (
            <li key={w.slug}>
              <Cover w={w} mode={mode} />
              <b>{w.title}</b>
              <small>
                {w.kind} · 관계도 {w.maps.length}개
              </small>
              <span className="x-wtags">
                {w.tags.map((t) => (
                  <a key={t} href={listHref(null, t)} onClick={onNav}>
                    #{t}
                  </a>
                ))}
              </span>
            </li>
          ))}
        </ol>
      ) : (
        <div className="x-empty">
          <p>
            {q ? `‘${q}’에 맞는 작품이 아직 없어요.` : '아직 작품이 없어요.'}
            <br />
            읽고 있는 작품이라면 직접 관계도를 만들어 보세요.
          </p>
          <NewWork initial={q} label={q ? `‘${q}’ 관계도 만들기` : '관계도 만들기'} className="x-btn primary" />
        </div>
      )}
    </section>
  )
}
