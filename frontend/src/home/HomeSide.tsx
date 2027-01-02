import { BookIcon, HomeIcon, MapIcon, RankIcon, UsersIcon } from '../components/icons'
import { Link, mapPath } from '../router'
import type { MyMap } from '../types'
import { Cover } from './Cover'

/** 홈 왼쪽 메뉴 (디자인 14장). 화면에 없는 칸은 메뉴에도 넣지 않는다. 좁은 화면에서는 위쪽 가로 줄이 된다. */
export function HomeSide({ recent, joined, ranked }: { recent: MyMap[]; joined: boolean; ranked: boolean }) {
  return (
    <aside className="side">
      <h1>
        <Link to="/">등장인물 관계도</Link>
      </h1>
      <nav aria-label="주 메뉴">
        <Link to="/" aria-current="page">
          <HomeIcon />홈
        </Link>
        <a href="#mine">
          <MapIcon />내 관계도
        </a>
        {joined && (
          <a href="#joined">
            <UsersIcon />참여 중
          </a>
        )}
        {ranked && (
          <a href="#ranked">
            <RankIcon />인기 작품
          </a>
        )}
        <a href="#browse">
          <BookIcon />작품 둘러보기
        </a>
      </nav>
      {recent.length > 0 && (
        <div className="side-recent">
          <h2>최근에 그린 관계도</h2>
          <ul>
            {recent.slice(0, 3).map((m) => (
              <li key={m.mapId}>
                <Link to={mapPath(m.mapId, m.snapshotId)}>
                  <Cover workId={m.workId} />
                  <span>{m.title}</span>
                </Link>
              </li>
            ))}
          </ul>
        </div>
      )}
    </aside>
  )
}
