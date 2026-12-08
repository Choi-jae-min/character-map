import { Initial } from './PopularMaps'

/** 새로 올라온 공개 시점 하나. 공개 범위(정책 5장)가 생기면 서버에서 받는다. */
export interface FreshSnapshot {
  id: number
  workTitle: string
  snapshotName: string
  previousName: string | null
  owner: string
  when: string
  href: string
}

/**
 * 새로 올라온 시점 (어두운 띠). 아직 공개 기능이 없어서 FEATURES.freshSnapshots로 숨겨 둔다.
 * 띠는 밝은/어두운 모드와 상관없이 늘 어두운 색이다.
 */
export function FreshSnapshots({ items }: { items: FreshSnapshot[] }) {
  if (items.length === 0) return null
  return (
    <section aria-labelledby="new-title" className="fresh">
      <div className="fresh-inner">
        <div className="sec-title">
          <h2 id="new-title">새로 올라온 시점</h2>
          <p>연재가 이어지면 관계도도 새 시점으로 이어져요</p>
        </div>
        <div className="fresh-grid">
          {items.map((f) => (
            <a key={f.id} href={f.href} className="fresh-card">
              <div className="fresh-top">
                <span className="pill accent">{f.snapshotName}</span>
                <span className="small fresh-when">{f.when}</span>
              </div>
              <div className="map-title">{f.workTitle}</div>
              <div className="fresh-by">
                <Initial name={f.owner} />
                {f.owner}님{f.previousName && ` · ${f.previousName}에서 이어짐`}
              </div>
            </a>
          ))}
        </div>
      </div>
    </section>
  )
}
