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

export interface SnapshotDetail {
  id: number
  workId: number
  name: string
  relationsText: string
  relations: Relation[]
  cards: Card[]
  labelColors: Record<string, string>
}

export interface WorkDetail {
  id: number
  title: string
  snapshots: { id: number; name: string }[]
  affiliations: Affiliation[]
}

export type Point = { x: number; y: number }
