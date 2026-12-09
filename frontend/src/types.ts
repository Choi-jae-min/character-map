export type Direction = 'one' | 'both' | 'none'
export type RelStatus = 'open' | 'secret' | 'ended'

/** 관계 한 줄. color는 색 이름(슬롯) 또는 직접 고른 "#rrggbb". */
export interface Relation {
  a: string
  b: string
  kind: Direction
  label: string
  color: string | null
  starred: boolean
  status: RelStatus
}

export interface Card {
  name: string
  x: number | null
  y: number | null
  description: string | null
  badges: string | null
  /** 주요 인물 직접 표시. null이면 자동. */
  main: boolean | null
  affiliations: number[]
  photoVersion: number | null
}

export interface Affiliation {
  id: number
  name: string
}

/** 시점 이름과 몇 화까지 (없으면 null). */
export interface SnapshotInfo {
  id: number
  name: string
  episode: number | null
}

export interface SnapshotDetail {
  id: number
  mapId: number
  name: string
  episode: number | null
  relationsText: string
  relations: Relation[]
  cards: Card[]
  labelColors: Record<string, string>
}

export type Visibility = 'private' | 'public'

/** 관계도 하나: 가리키는 작품, 작성자, 공개 범위, 시점·소속 목록. */
export interface MapDetail {
  id: number
  workId: number
  title: string
  genre: string | null
  owner: string
  visibility: Visibility
  version: number
  snapshots: SnapshotInfo[]
  affiliations: Affiliation[]
}

export interface WorkInfo {
  id: number
  title: string
  genre: string | null
}

export type Point = { x: number; y: number }

/** 작품 목록·검색 한 줄. mapId·latestSnapshot은 가장 최근에 고친 관계도 (없으면 null). */
export interface WorkSummary {
  id: number
  title: string
  genre: string | null
  mapCount: number
  latestSnapshot: string | null
  mapId: number | null
}

/** 홈 "내 관계도" 카드 하나: 관계도와 그 관계도에서 최근에 고친 시점. */
export interface MyMap {
  mapId: number
  workId: number
  title: string
  genre: string | null
  snapshotId: number
  snapshotName: string
  episode: number | null
  people: number
  relations: number
  updatedAt: string
  visibility: Visibility
}

export interface HomeData {
  stats: { people: number; relations: number; works: number }
  maps: MyMap[]
}
