import { ETC } from '../genres'
import { Link, workPath } from '../router'
import type { WorkSummary } from '../types'
import { Cover } from './Cover'

/** 공개 관계도가 많은 작품 1~5위. 공개 관계도가 하나도 없는 작품은 넣지 않는다. */
export const rankWorks = (works: WorkSummary[] | null) =>
  (works ?? [])
    .filter((w) => w.mapCount > 0)
    .sort((a, b) => b.mapCount - a.mapCount || b.id - a.id)
    .slice(0, 5)

export function RankedWorks({ items }: { items: WorkSummary[] }) {
  if (items.length === 0) return null
  return (
    <section id="ranked" aria-labelledby="ranked-title" className="home-sec">
      <div className="sec-title">
        <h2 id="ranked-title">인기 작품</h2>
        <p>공개 관계도가 많은 순서예요</p>
      </div>
      <ol className="poster-row">
        {items.map((w, i) => (
          <li key={w.id}>
            <Link to={workPath(w.id)} className="poster">
              <Cover workId={w.id} rank={i + 1} />
              <b>{w.title}</b>
              <span className="mute small">{w.genre ?? ETC}</span>
              <span className="poster-count">공개 관계도 {w.mapCount}개</span>
            </Link>
          </li>
        ))}
      </ol>
    </section>
  )
}
