import { snapLabel } from '../api'
import { Link, mapPath } from '../router'
import type { MyMap } from '../types'
import { whenText } from './MyMaps'

/** 참여 중 (정책 11장): 내가 공동작업자로 들어간 관계도. 작성자 아이디를 같이 보여 준다. */
export function JoinedMaps({ items }: { items: MyMap[] }) {
  if (items.length === 0) return null
  return (
    <section id="joined" aria-labelledby="joined-title" className="home-sec">
      <div className="sec-title">
        <h2 id="joined-title">참여 중</h2>
        <p>다른 사람이 만들고 나를 초대한 관계도예요</p>
      </div>
      <ul className="work-rows">
        {items.map((m) => (
          <li key={m.mapId}>
            <Link to={mapPath(m.mapId, m.snapshotId)}>
              <b className="map-title">{m.title}</b>
              <span className="pill">{snapLabel({ name: m.snapshotName, episode: m.episode })}</span>
              <span className="mute small push">작성자 {m.owner}</span>
              <span className="mute small count">{whenText(m.updatedAt)}</span>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  )
}
