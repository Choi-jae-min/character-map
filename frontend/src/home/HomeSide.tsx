import type { ReactNode } from 'react'
import { Link, mapPath } from '../router'
import type { MyMap } from '../types'
import { Cover } from './Cover'

const Icon = ({ children }: { children: ReactNode }) => (
  <svg width="22" height="22" viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
    {children}
  </svg>
)
const ICONS = {
  home: <path d="M4 11l8-7 8 7v9h-5v-6H9v6H4z" />,
  map: (
    <>
      <circle cx="6" cy="6" r="2.5" />
      <circle cx="18" cy="8" r="2.5" />
      <circle cx="11" cy="18" r="2.5" />
      <path d="M8.4 6.5l7.2 1M16.6 10.2l-4.2 5.6M7 8.3l3 7.3" />
    </>
  ),
  users: (
    <>
      <circle cx="9" cy="8" r="3.5" />
      <path d="M3 20c0-3.5 2.7-6 6-6s6 2.5 6 6M16 5a3.5 3.5 0 010 6.5M18 14.5c2 .8 3 2.8 3 5.5" />
    </>
  ),
  rank: <path d="M5 20v-7h4v7M10 20V5h4v15M15 20v-10h4v10" />,
  book: <path d="M5 4h12a2 2 0 012 2v14H7a2 2 0 01-2-2zM9 4v16" />,
}

/** 홈 왼쪽 메뉴 (디자인 14장). 화면에 없는 칸은 메뉴에도 넣지 않는다. 좁은 화면에서는 위쪽 가로 줄이 된다. */
export function HomeSide({ recent, joined, ranked }: { recent: MyMap[]; joined: boolean; ranked: boolean }) {
  return (
    <aside className="side">
      <h1>
        <Link to="/">등장인물 관계도</Link>
      </h1>
      <nav aria-label="주 메뉴">
        <Link to="/" aria-current="page">
          <Icon>{ICONS.home}</Icon>홈
        </Link>
        <a href="#mine">
          <Icon>{ICONS.map}</Icon>내 관계도
        </a>
        {joined && (
          <a href="#joined">
            <Icon>{ICONS.users}</Icon>참여 중
          </a>
        )}
        {ranked && (
          <a href="#ranked">
            <Icon>{ICONS.rank}</Icon>인기 작품
          </a>
        )}
        <a href="#browse">
          <Icon>{ICONS.book}</Icon>작품 둘러보기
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
